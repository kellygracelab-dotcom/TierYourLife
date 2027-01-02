package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierItemEntity
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeepBoardRequestDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptItemDto
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptNoteDto
import com.artiuillab.tieryourlife.feature.tier.data.repository.RoomCardNotes
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A person's own words about a card go to their account and come back (CONTRACT.md of 02.01.2027, 1 and 3). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NoteSyncTest : SyncEngineBench() {

    private var clock = 1_000L
    private val notes by lazy { RoomCardNotes(database.cardNoteDao(), { someone }, { clock }) }

    private suspend fun card(uid: String): TierItemEntity = dao.itemsOf(dao.boardByUid(uid)!!.id).single()

    private suspend fun write(uid: String, text: String) {
        val card = card(uid)
        notes.keep(card.id, text, seen = card.note.orEmpty())
    }

    private fun KeepBoardRequestDto.cardJson(): JsonObject =
        networkJson.encodeToJsonElement(KeepBoardRequestDto.serializer(), this).jsonObject.getValue("items").jsonArray.single().jsonObject

    private fun KeptBoardDto.saying(text: String?, at: Long = 500) =
        copy(items = items.map { it.copy(note = text?.let { said -> networkJson.encodeToJsonElement(KeptNoteDto(said, at, at)) }) })

    @Test
    fun words_goUpWithTheCard_andTheirRemovalIsSaid_once() = runBlocking {
        val uid = givenLocalBoard("Films")
        engine().sync()
        assertFalse("never written: the account keeps what it has", "note" in boards.kept.last().second.cardJson())

        write(uid, "Loved it")
        engine().sync()
        val sent = boards.kept.last().second.cardJson().getValue("note").jsonObject
        assertEquals(JsonPrimitive("Loved it"), sent["text"])
        assertEquals(JsonPrimitive(1_000L), sent["createdAt"])
        assertEquals(JsonPrimitive(1_000L), sent["updatedAt"])

        clock = 2_000
        write(uid, "")
        engine().sync()
        assertEquals(JsonNull, boards.kept.last().second.cardJson()["note"])
        assertEquals(3, boards.kept.size)

        engine().sync()
        assertEquals("nothing changed since", 3, boards.kept.size)
    }

    @Test
    fun wordsFromTheAccount_comeDown_andTheirRemovalToo() = runBlocking {
        boards.server["b"] = theirBoard("b", "Films", revision = 1, fingerprint = "one").saying("Loved it")
        engine().sync()
        assertEquals("Loved it", card("b").note)
        assertEquals(500L, card("b").noteChangedAt)

        boards.server["b"] = theirBoard("b", "Films", revision = 2, fingerprint = "two").saying(null)
        engine().sync()
        assertNull(card("b").note)
    }

    @Test
    fun anUnreadableNote_isNone_andTheRestOfTheBoardComes() = runBlocking {
        val board = theirBoard("b", "Films", revision = 1)
        boards.server["b"] = board.copy(items = board.items.map { it.copy(note = JsonPrimitive("odd")) })

        engine().sync()

        assertEquals("Doom", card("b").title)
        assertNull(card("b").note)
    }

    @Test
    fun aBoardTakenByTheBuildBefore_learnsItsWords_evenWithNothingChangedSince() = runBlocking {
        // Taken down without the words: what was read and what was written down differ.
        boards.server["b"] = theirBoard("b", "Films", revision = 1, fingerprint = "with words")
        engine().sync()
        boards.server["b"] = boards.server.getValue("b").saying("Loved it")
        val updated = FakeAppPreferences(notesLearned = false)

        engine(preferences = updated).sync()

        assertEquals("Loved it", card("b").note)
        assertTrue(updated.notesLearned(someone))
    }

    @Test
    fun whatWasWrittenHereBeforeThatPass_staysBesideTheAccounts() = runBlocking {
        boards.server["b"] = theirBoard("b", "Films", revision = 1, fingerprint = "with words")
        engine().sync()
        write("b", "Mine")
        boards.server["b"] = boards.server.getValue("b").saying("Loved it")

        engine(preferences = FakeAppPreferences(notesLearned = false)).sync()

        assertEquals("Mine\n\nLoved it", card("b").note)
        assertEquals(card("b").note, (boards.kept.single().second.cardJson().getValue("note").jsonObject["text"] as JsonPrimitive).content)
    }

    @Test
    fun wordsWrittenOnTwoDevices_areBothOnTheOneBoard() = runBlocking {
        val uid = givenLocalBoard("Films")
        engine().sync()
        val agreedOn = boards.server.getValue(uid)
        clock = 9_000
        write(uid, "On the phone")
        val sent = boards.kept.last().second
        boards.server[uid] = agreedOn.copy(
            revision = agreedOn.revision + 1,
            fingerprint = "site",
            displayMode = sent.displayMode,
            tiers = sent.tiers,
            items = sent.items,
        ).saying("On the site", at = 8_000)

        engine().sync()

        assertEquals("On the phone\n\nOn the site", card(uid).note)
        assertEquals("one board still", 1, dao.allBoards().size)
        assertEquals(card(uid).note, (boards.kept.last().second.cardJson().getValue("note").jsonObject["text"] as JsonPrimitive).content)
    }

    @Test
    fun aListInTheTrash_keepsItsWordsInTheAccount() = runBlocking {
        val uid = givenLocalBoard("Films")
        write(uid, "Loved it")
        database.tierDao().markTierListsDeleted(listOf(dao.boardByUid(uid)!!.id), deletedAt = 5)

        engine().sync()

        assertTrue("note" in boards.kept.last().second.cardJson())
    }

    @Test
    fun aCardsCatalogueId_goesUp_andComesDown() = runBlocking {
        val board = theirBoard("b", "Films", revision = 1)
        boards.server["b"] = board.copy(items = board.items.map { it.copy(catalogueId = "tmdb:movie:603") })
        engine().sync()
        assertEquals("tmdb:movie:603", card("b").catalogueId)

        write("b", "Loved it")
        engine().sync()

        assertEquals(JsonPrimitive("tmdb:movie:603"), boards.kept.last().second.cardJson()["catalogueId"])
    }

    @Test
    fun nothingThatIsLogged_holdsTheWords() {
        val secret = "my own words"
        val item = KeptItemDto(uid = "a", tierUid = "t", position = 0, title = "A", note = networkJson.encodeToJsonElement(KeptNoteDto(secret, 1, 1)))
        val kept = TierItemEntity(tierId = 1, position = 0, title = "A", imageUrl = null, note = secret)
        listOf(item, kept, KeptNoteDto(secret, 1, 1)).forEach { assertFalse(secret in it.toString()) }

        val broken = """{"uid":"a","revision":"$secret","title":"T"}"""
        val failure = assertThrows(SerializationException::class.java) { networkJson.decodeFromString<KeptBoardDto>(broken) }
        assertFalse(failure.message.orEmpty(), secret in failure.stackTraceToString())
    }
}
