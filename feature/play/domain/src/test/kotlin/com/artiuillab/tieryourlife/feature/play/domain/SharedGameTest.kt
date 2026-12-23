package com.artiuillab.tieryourlife.feature.play.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedGameTest {

    /** Place into (PROPOSAL.md of 23.12): after keepTier, only when chosen, and never with a game that keeps its tier. */
    @Test
    fun `the tiers a result goes into are written last and read strictly`() {
        val plain = """{"kind":"swiss","count":3,"seed":7,"refine":false,"ids":["a","b","c"],"history":[],"round":1,"startedAt":5}"""
        val into = plain.dropLast(1) + ""","into":["s","a"],"leaveRest":true}"""
        val game = SharedGameJson.decode(into)!!
        assertEquals(listOf("s", "a"), game.into)
        assertEquals(true, game.leaveRest)
        assertEquals(into, SharedGameJson.encode(game))
        assertEquals(null, SharedGameJson.decode(plain)!!.into)
        assertEquals(null, SharedGameJson.decode(plain.dropLast(1) + ""","leaveRest":true}"""))
        assertEquals(null, SharedGameJson.decode(plain.dropLast(1) + ""","into":[]}"""))
        assertEquals(null, SharedGameJson.decode(plain.dropLast(1) + ""","scope":["s"],"keepTier":true,"into":["s"]}"""))
    }

    @Test
    fun `the tiers a result goes into reach the account and come back`() {
        val game = SavedGame(GameSpec(GameKind.Swiss, 3, 7), listOf(1L, 2L, 3L), emptyList(), round = 1, startedAt = 5, into = listOf(10L, 11L), leaveRest = true)
        val shared = game.shared({ "c$it" }, { "t$it" }, now = 9)!!
        assertEquals(listOf("t10", "t11"), shared.into)
        assertEquals(true, shared.leaveRest)
        val back = SharedGameJson.decode(SharedGameJson.encode(shared))!!.local({ it.drop(1).toLong() }, { it.drop(1).toLong() })
        assertEquals(game.copy(onBoard = true), back)
        assertEquals("a tier without a uid keeps the game on this phone", null, game.shared({ "c$it" }, { null }, now = 9))
    }

    @Test
    fun `a tier the result goes into that is gone changes the board under the game`() {
        val game = SavedGame(GameSpec(GameKind.Swiss, 3, 7), listOf(1L, 2L, 3L), emptyList(), round = 1, startedAt = 5, into = listOf(10L, 11L))
        assertEquals(Resumption.Ready(game), game.resumeOn(listOf(1L, 2L, 3L), listOf(10L, 11L, 12L)))
        assertEquals(Resumption.Changed, game.resumeOn(listOf(1L, 2L, 3L), listOf(10L, 12L)))
    }

    /** The proxy's functions/test/shared-play-example.json, as both clients must write it. */
    private val sharedExample =
        """{"kind":"swiss","count":4,"seed":7,"refine":false,"ids":["a","b","c","d"],"history":[[0,1,0],[2,3,null]],""" +
            """"round":1,"startedAt":1793146000000,"scope":["t-s"],"keepTier":true}"""

    /** The same file as it sits in the proxy, spaced out. */
    private val sharedExampleAsFiled = """
        {
          "kind": "swiss",
          "count": 4,
          "seed": 7,
          "refine": false,
          "ids": ["a", "b", "c", "d"],
          "history": [[0, 1, 0], [2, 3, null]],
          "round": 1,
          "startedAt": 1793146000000,
          "scope": ["t-s"],
          "keepTier": true
        }
    """.trimIndent()

    private val exampleGame = SharedGame(
        spec = GameSpec(GameKind.Swiss, 4, seed = 7, refine = false),
        ids = listOf("a", "b", "c", "d"),
        history = listOf(Outcome(0, 1, winner = 0), Outcome(2, 3, winner = null)),
        round = 1,
        startedAt = 1_793_146_000_000,
        scope = listOf("t-s"),
        keepTier = true,
    )

    /** The same game on this phone: cards 11..14, the tier 5. */
    private val exampleOnThisPhone = SavedGame(
        spec = GameSpec(GameKind.Swiss, 4, seed = 7, refine = false),
        ids = listOf(11, 12, 13, 14),
        history = exampleGame.history,
        round = 1,
        startedAt = 1_793_146_000_000,
        scope = listOf(5),
        keepTier = true,
    )
    private val itemUids = mapOf(11L to "a", 12L to "b", 13L to "c", 14L to "d")
    private val tierUids = mapOf(5L to "t-s")

    @Test
    fun theSharedExample_isWrittenExactly() {
        val shared = exampleOnThisPhone.shared(itemUids::get, tierUids::get, now = Long.MAX_VALUE)

        assertEquals(sharedExample, shared?.let(SharedGameJson::encode))
    }

    @Test
    fun theSharedExample_readsBackAsTheSameGame() {
        val read = SharedGameJson.decode(sharedExampleAsFiled)

        assertEquals(exampleGame, read)
        val ids = itemUids.entries.associate { (id, uid) -> uid to id }
        val tiers = tierUids.entries.associate { (id, uid) -> uid to id }
        assertEquals(exampleOnThisPhone.copy(onBoard = true), read?.local(ids::get, tiers::get))
    }

    @Test
    fun theWholeBoard_saysNoScope_andKeepTierOnlyWhenTrue() {
        val whole = exampleGame.copy(scope = null, keepTier = false)

        val json = SharedGameJson.encode(whole)

        assertFalse("scope" in json)
        assertFalse("keepTier" in json)
        assertTrue(json.endsWith(""""round":1,"startedAt":1793146000000}"""))
    }

    // Every tier of the scope gone from this board leaves an empty one, which the proxy and the decoder below refuse.
    @Test
    fun anEmptyScope_isWrittenAsTheWholeBoard_andReadsBack() {
        val json = SharedGameJson.encode(exampleGame.copy(scope = emptyList(), keepTier = false))

        assertEquals(SharedGameJson.encode(exampleGame.copy(scope = null, keepTier = false)), json)
        assertEquals(exampleGame.copy(scope = null, keepTier = false), SharedGameJson.decode(json))
    }

    @Test
    fun aGameOverATierThisPhoneLacks_isNeverWrittenBackAsTheWholeBoard() {
        val local = exampleGame.local(mapOf("a" to 11L, "b" to 12L, "c" to 13L, "d" to 14L)::get, mapOf<String, Long>()::get)

        assertNull(local.shared(itemUids::get, tierUids::get, now = Long.MAX_VALUE))
    }

    @Test
    fun keepingTheTier_meansNothingOverTwoTiers_andIsNotWritten() {
        val json = SharedGameJson.encode(exampleGame.copy(scope = listOf("t-s", "t-a"), keepTier = true))

        assertFalse("keepTier" in json)
        assertEquals(false, SharedGameJson.decode(json)?.keepTier)
    }

    @Test
    fun aClockRunningAhead_neverStartsAGameLaterThanNow() {
        val shared = exampleOnThisPhone.copy(startedAt = 2_000).shared(itemUids::get, tierUids::get, now = 1_500)

        assertEquals(1_500L, shared?.startedAt)
    }

    @Test
    fun aCardWithoutAUid_keepsTheGameOnThisPhone() {
        assertNull(exampleOnThisPhone.shared({ id -> itemUids[id]?.takeUnless { id == 14L } }, tierUids::get, now = Long.MAX_VALUE))
        assertNull(exampleOnThisPhone.shared({ "" }, tierUids::get, now = Long.MAX_VALUE))
    }

    @Test
    fun cardsAndTiersThisBoardDoesNotHave_comeBackAsDeleted() {
        val local = exampleGame.local(mapOf("a" to 11L, "c" to 13L)::get, mapOf<String, Long>()::get)

        assertEquals(listOf(11L, -2L, 13L, -4L), local.ids)
        assertEquals(listOf(MISSING_TIER), local.scope)
        assertEquals(Resumption.Changed, local.copy(scope = null).resumeOn(listOf(11L, 13L)))
    }

    @Test
    fun aGoneTierOfTheArea_neverWidensTheGameToTheWholeBoard() {
        val local = exampleGame.local(mapOf("a" to 11L, "b" to 12L, "c" to 13L, "d" to 14L)::get, mapOf<String, Long>()::get)

        assertEquals(Resumption.Changed, local.resumeOn(listOf(11L, 12L, 13L, 14L), tiers = listOf(5L, 6L)))
        assertTrue(local.lostTier(listOf(5L, 6L)))
    }

    @Test
    fun anythingButAWholeValidGame_isNoGame() {
        val broken = listOf(
            "not json",
            "[]",
            sharedExample.replace(""""kind":"swiss"""", """"kind":"ladder""""),
            sharedExample.replace(""""count":4""", """"count":5"""),
            sharedExample.replace(""""ids":["a","b","c","d"]""", """"ids":["a","a","c","d"]"""),
            sharedExample.replace("[0,1,0]", "[0,1,2]"),
            sharedExample.replace("[0,1,0]", "[0,0,null]"),
            sharedExample.replace("[0,1,0]", "[0,4,0]"),
            sharedExample.replace(""""round":1""", """"round":-1"""),
            sharedExample.replace(""""startedAt":1793146000000""", """"startedAt":0"""),
            sharedExample.replace(""""refine":false""", """"refine":"false""""),
            sharedExample.replace(""""scope":["t-s"]""", """"scope":[]"""),
            sharedExample.replace(""""seed":7""", """"seed":4294967296"""),
        )
        broken.forEach { raw -> assertNull(raw, SharedGameJson.decode(raw)) }
    }

    @Test
    fun theNewerCopyIsOffered_byStartThenAnswers_theBoardsOnATie() {
        val inFile = exampleOnThisPhone
        val longerOnBoard = inFile.copy(history = inFile.history + Outcome(0, 2, winner = 2), onBoard = true)
        val olderOnBoard = inFile.copy(startedAt = inFile.startedAt - 1, onBoard = true)

        assertEquals(longerOnBoard, latestGame(onBoard = longerOnBoard, inFile = inFile))
        assertEquals(inFile, latestGame(onBoard = olderOnBoard, inFile = inFile))
        // On a tie the board's copy, whose cards were found by uid on the rows there are now.
        val sameOnBoard = inFile.copy(ids = listOf(21, 22, 23, 24), onBoard = true)
        assertEquals(sameOnBoard, latestGame(onBoard = sameOnBoard, inFile = inFile))
        assertEquals(olderOnBoard, latestGame(onBoard = olderOnBoard, inFile = null))
    }

    @Test
    fun aFileCopyGoneFromTheBoard_endedElsewhere_whileOneNeverSentStillCounts() {
        assertNull(latestGame(onBoard = null, inFile = exampleOnThisPhone.copy(onBoard = true)))
        assertEquals(exampleOnThisPhone, latestGame(onBoard = null, inFile = exampleOnThisPhone))
    }

    @Test
    fun smart_carriesItsTiers_betweenStartedAtAndScope_andNeedsThem() {
        val smart = exampleGame.copy(spec = GameSpec(GameKind.Smart, 4, seed = 7, tiers = 3), round = 0)

        val json = SharedGameJson.encode(smart)

        assertTrue(json, json.contains(""""startedAt":1793146000000,"tiers":3,"scope":["t-s"]"""))
        assertEquals(smart, SharedGameJson.decode(json))
        assertNull(SharedGameJson.decode(json.replace(""""tiers":3,""", "")))
        assertNull(SharedGameJson.decode(json.replace(""""tiers":3""", """"tiers":5""")))
        assertNull(SharedGameJson.decode(json.replace(""""tiers":3""", """"tiers":0""")))
    }

    @Test
    fun theOtherGames_neitherWriteNorKeepTiers() {
        assertEquals(sharedExample, SharedGameJson.encode(exampleGame.copy(spec = exampleGame.spec.copy(tiers = 3))))
        val withTiers = sharedExample.replace(""""startedAt":1793146000000,""", """"startedAt":1793146000000,"tiers":3,""")

        assertEquals(exampleGame, SharedGameJson.decode(withTiers))
    }
}
