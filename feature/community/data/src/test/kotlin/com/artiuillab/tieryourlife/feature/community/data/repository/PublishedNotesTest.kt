package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.network.ProxyModule
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheDao
import com.artiuillab.tieryourlife.feature.community.data.cache.FeedCacheEntity
import com.artiuillab.tieryourlife.feature.community.data.cache.KeptNotes
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListNotesApi
import com.artiuillab.tieryourlife.feature.community.domain.model.ListNotes
import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChange
import com.artiuillab.tieryourlife.feature.community.domain.repository.NotesChangedElsewhere
import com.artiuillab.tieryourlife.feature.tier.domain.model.CardNote
import com.artiuillab.tieryourlife.feature.tier.domain.model.Tier
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.sync.OwnPictures
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PublishedNotesTest {

    private var me: String? = "A"
    private val requests = mutableListOf<String>()
    private var answer: () -> Pair<Int, String> = { 200 to "{}" }

    private val retrofit = ProxyModule.proxyRetrofit(
        "https://example.test/",
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests += "${request.method} ${request.url.encodedPath} ${request.tag(ExpectedUser::class.java)?.uid} " +
                Buffer().also { request.body?.writeTo(it) }.readUtf8()
            val (code, body) = answer()
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(code).message("-")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build(),
    )
    private val dao = MemoryDao()
    private var notes = fresh()

    private fun fresh() = RetrofitPublishedNotes(retrofit.create(ListNotesApi::class.java), KeptNotes(dao)) { me }

    private val own = """{"version":4,"show":true,"hidden":["h"],"notes":[{"at":0,"card":"a","text":"One"}],"waiting":[{"at":0,"card":"a","text":"One!"}]}"""
    private val kept = ListNotes(4, true, setOf("h"), mapOf("a" to "One"), mapOf("a" to "One!"))

    @Test
    fun `what the server said is kept for this account, also by a later process`() = runBlocking {
        answer = { 200 to own }
        assertEquals(kept, notes.read("list").getOrThrow())
        assertEquals(listOf("GET /lists/list/notes A "), requests)
        notes = fresh()
        assertEquals(kept, notes.own("list").first())
        me = "B"
        assertNull(notes.own("list").first())
    }

    @Test
    fun `hiding goes without a version and takes the words from everywhere others read them`() = runBlocking {
        answer = { 200 to own }
        notes.read("list")
        answer = { 200 to """{"version":5,"show":true,"hidden":["a","h"]}""" }
        val after = notes.change("list", NotesChange.Hide("a")).getOrThrow()
        assertEquals("""PUT /lists/list/notes A {"hide":["a"]}""", requests.last())
        assertEquals(ListNotes(5, true, setOf("a", "h"), emptyMap(), emptyMap()), after)
        assertEquals(after, notes.own("list").first())
    }

    @Test
    fun `turning it off is said without a version, showing with the last one`() = runBlocking {
        answer = { 200 to own }
        notes.read("list")
        answer = { 200 to """{"version":5,"show":false,"hidden":["h"]}""" }
        assertTrue(notes.change("list", NotesChange.Stop).getOrThrow().out.isEmpty())
        assertEquals("""PUT /lists/list/notes A {"show":false}""", requests.last())
        answer = { 200 to """{"version":6,"show":true,"hidden":[]}""" }
        notes.change("list", NotesChange.Show(unhide = "h"))
        assertEquals("""PUT /lists/list/notes A {"show":true,"unhide":["h"],"version":5}""", requests.last())
    }

    @Test
    fun `a failure changes nothing that was known`() = runBlocking {
        answer = { 200 to own }
        notes.read("list")
        answer = { 500 to "" }
        assertTrue(notes.change("list", NotesChange.Hide("a")).isFailure)
        assertTrue(notes.read("list").isFailure)
        assertEquals(kept, notes.own("list").first())
    }

    @Test
    fun `another device's choice is taken, and the change is not sent again`() = runBlocking {
        answer = { 200 to own }
        notes.read("list")
        answer = { 409 to """{"code":"NOTES_CHANGED","version":9,"show":false,"hidden":[]}""" }
        assertTrue(notes.change("list", NotesChange.Unhide("h")).exceptionOrNull() is NotesChangedElsewhere)
        assertEquals(2, requests.size)
        assertEquals(ListNotes(9, false, emptySet(), emptyMap(), emptyMap()), notes.own("list").first())
    }

    @Test
    fun `showing a list never read asks for its version first`() = runBlocking {
        answer = { 200 to if (requests.last().startsWith("GET")) """{"version":2,"show":false}""" else """{"version":3,"show":true}""" }
        notes.change("list", NotesChange.Show())
        assertEquals(listOf("GET /lists/list/notes A ", """PUT /lists/list/notes A {"show":true,"version":2}"""), requests)
    }

    @Test
    fun `nothing of the words is in a request for a list out of sight`() = runBlocking {
        me = null
        assertTrue(notes.read("list").isFailure)
        assertTrue(notes.change("list", NotesChange.Stop).isFailure)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `a reader gets the words by place`() = runBlocking {
        answer = { 200 to """{"version":4,"notes":[{"at":2,"text":"Good"},{"at":3,"text":" "}]}""" }
        assertEquals(mapOf(2 to "Good"), notes.readAsReader("list").getOrThrow().words)
    }

    private val board = TierList(
        1, "Films",
        listOf(
            Tier(1, "S", "#000000", "#FFFFFF", listOf(card("a", "One "), card("b", null))),
            Tier(2, "", "#000000", "#FFFFFF", listOf(card("c", "Three\n\nlines")), isPool = true),
        ),
        uid = "board", publishedId = "list",
    )

    @Test
    fun `an Update names the cards by their place and sends the words untouched`() = runBlocking {
        answer = { 200 to """{"id":"list","updateUnderReview":true,"notes":{"version":7,"show":true,"cards":[2],"hidden":["a"]}}""" }
        val shown = ListNotes(6, true, setOf("x"), out = mapOf("a" to "One"))
        val sending = NotesToSend.update(board, shown)
        val sent = ownedPublication(board, "A", { me }, NoPictures, retrofit.create(CommunityApi::class.java), "key", sending).answer.sentNotes(board, sending)!!
        assertTrue(requests.single(), """"notes":{"cards":[{"at":0,"card":"a","text":"One "},{"at":2,"card":"c","text":"Three\n\nlines"}]}""" in requests.single())
        // Hidden on another device meanwhile: that one is not among what went.
        assertEquals(mapOf("c" to "Three\n\nlines"), sent.words)
        assertEquals(ListNotes(7, true, setOf("a"), emptyMap(), mapOf("c" to "Three\n\nlines")), shown.after(sent))
    }

    @Test
    fun `words kept to oneself are hidden, not sent`() = runBlocking {
        answer = { 200 to """{"id":"list"}""" }
        val sending = NotesToSend.update(board, ListNotes(6, true, out = mapOf("a" to "One")), keep = setOf("c", "a"))
        ownedPublication(board, "A", { me }, NoPictures, retrofit.create(CommunityApi::class.java), "key", sending)
        assertTrue(requests.single(), """"notes":{"cards":[{"at":0,"card":"a","text":"One "}],"hide":["c"]}""" in requests.single())
        assertFalse("Three" in requests.single())
    }

    @Test
    fun `a first publish says how the switch stood, and only with it on sends words`() = runBlocking {
        answer = { 200 to """{"id":"list"}""" }
        val first = board.copy(publishedId = null)
        val api = retrofit.create(CommunityApi::class.java)
        ownedPublication(first, "A", { me }, NoPictures, api, notes = NotesToSend.first(first, show = false))
        assertTrue(requests.last(), """"notes":{"show":false,"cards":[]}""" in requests.last())
        ownedPublication(first, "A", { me }, NoPictures, api, notes = NotesToSend.first(first, show = true))
        assertTrue(requests.last(), """"notes":{"show":true,"cards":[{"at":0""" in requests.last())
        ownedPublication(first, "A", { me }, NoPictures, api, notes = NotesToSend.first(first, show = null))
        assertFalse(requests.last(), "notes" in requests.last())
    }

    @Test
    fun `nothing is sent of a list that shows no words, was never asked about, or ranks somebody's`() {
        for (notes in listOf(null, ListNotes(), ListNotes(1, false))) assertNull(NotesToSend.update(board, notes))
        assertNull(NotesToSend.update(board.copy(rankingOf = "x"), ListNotes(1, true)))
        assertNull(NotesToSend.first(board.copy(publishedId = null, takenFrom = "x"), show = true))
    }

    @Test
    fun `too much text has its own refusal`() {
        answer = { 413 to """{"error":"Too much text on the cards","code":"TOO_LARGE"}""" }
        val failure = runCatching { runBlocking { ownedPublication(board, "A", { me }, NoPictures, retrofit.create(CommunityApi::class.java)) } }
        assertEquals(PublishError.TooMuchText, failure.exceptionOrNull()!!.asPublishError())
    }

    private fun card(uid: String, words: String?) = TierItem(uid.hashCode().toLong(), uid, null, uid = uid, note = words?.let { CardNote(it, 0, 0) })

    private object NoPictures : OwnPictures {
        override fun pictureIdOf(imageUrl: String?): String? = null
        override suspend fun sendNow(pictureIds: List<String>): Set<String> = emptySet()
    }

    private class MemoryDao : FeedCacheDao {
        private val rows = HashMap<String, FeedCacheEntity>()
        override suspend fun get(key: String) = rows[key]
        override suspend fun put(entity: FeedCacheEntity) {
            rows[entity.key] = entity
        }
        override suspend fun touch(key: String, at: Long) = Unit
        override suspend fun dropOpenedBefore(before: Long) = Unit
        override suspend fun drop(key: String) {
            rows.remove(key)
        }
    }
}
