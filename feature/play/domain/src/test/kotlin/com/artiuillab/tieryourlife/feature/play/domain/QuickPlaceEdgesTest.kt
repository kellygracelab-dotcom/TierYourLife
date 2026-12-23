package com.artiuillab.tieryourlife.feature.play.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The games of 23.12.2026: quick sort, new cards into a placed board, and the tiers' edges. */
class QuickPlaceEdgesTest {

    @Test
    fun `every card is sorted once, in the shuffle's order, before any duel`() {
        val spec = GameSpec(GameKind.Quick, 5, seed = 9, tiers = 3)
        val sorted = mutableListOf<Int>()
        val shown = mutableListOf<Int>()
        while (true) {
            shown += nextToSort(spec, sorted) ?: break
            assertNull(nextPair(spec, emptyList(), sorted))
            assertEquals(false, progress(spec, emptyList(), sorted).mainOver)
            sorted += 0
        }
        assertEquals(shuffled(5, 9), shown)
        assertNotNull(nextPair(spec, emptyList(), sorted))
    }

    @Test
    fun `stopped half way, quick sort places what was sorted and no more`() {
        val spec = GameSpec(GameKind.Quick, 4, seed = 2, tiers = 2)
        val order = shuffled(4, 2)
        val rows = quickResult(spec, emptyList(), listOf(1, QUICK_SKIPPED, 0))
        assertEquals(listOf(listOf(order[2]), listOf(order[0])), rows)
    }

    @Test
    fun `the first tier's duels put its best card first and touch no other card`() {
        val case = quickCases.last()
        val (history, _) = play(case)
        val rows = quickResult(case.spec, history, case.sorted)
        val top = topCards(case.spec, case.sorted)
        assertTrue(history.isNotEmpty() && history.all { it.first in top && it.second in top })
        assertEquals(top.minBy { case.rank[it] }, rows.first().first())
        assertEquals((0 until 50).toSet(), rows.flatten().toSet())
    }

    @Test
    fun `quick sort's time is the brief's`() {
        assertEquals(11, quickMinutes(200, 5))
        assertEquals(1, quickMinutes(3, 6))
    }

    @Test
    fun `each new card lands where its rank says, in three duels at most for five tiers`() {
        val case = placeCases.single { it.name.startsWith("eight") }
        val (history, planned) = play(case)
        val lowest = case.rank.takeLast(5)
        val expected = case.rank.take(8).map { rank -> lowest.indexOfFirst { rank < it }.takeIf { it >= 0 } ?: 4 }
        assertEquals(expected, placedTiers(case.spec, history))
        assertEquals("the brief's 24 duels", 24, planned.first())
        assertEquals(3, placeDuels(5))
    }

    @Test
    fun `five tiers' edges take twelve duels at most, and only a card that lost them all drops`() {
        assertEquals(12, edgeDuels(listOf(2, 4, 4, 4, 2)))
        val dropped = edgeCases.associate { it.name to droppedCards(it.spec, play(it).first) }
        assertEquals(emptyList<Int>(), dropped.getValue("in order: nobody moves"))
        assertEquals(listOf(1), dropped.getValue("the lowest of the first tier drops"))
        assertEquals(emptyList<Int>(), dropped.getValue("a skip holds the card"))
        assertEquals(listOf(0), dropped.getValue("the next lowest drops when the lowest won at once"))
    }

    @Test
    fun `no count ever grows, and each ends at what was played`() {
        (quickCases + placeCases + edgeCases).forEach { case ->
            val (history, planned) = play(case)
            assertEquals(case.name, planned.sortedDescending(), planned)
            assertEquals(case.name, history.size, planned.last())
        }
    }

    @Test
    fun `each goes to the account and back whole`() {
        listOf(quickCases.last(), placeCases.first(), edgeCases.first()).forEach { case ->
            val tiers = List(case.spec.tiers!!) { "t$it" }
            val game = SharedGame(case.spec, List(case.spec.count) { "c$it" }, play(case).first, case.sorted, round = 0, startedAt = 5, into = tiers)
            assertEquals(case.name, game, SharedGameJson.decode(SharedGameJson.encode(game)))
        }
    }

    @Test
    fun `a game that contradicts itself is no game`() {
        val quick = """{"kind":"quick","count":4,"seed":7,"refine":false,"ids":["a","b","c","d"],"history":[],"sorted":[0,-1],"round":0,"startedAt":5,"tiers":2,"into":["s","a"]}"""
        assertEquals(listOf(0, QUICK_SKIPPED), SharedGameJson.decode(quick)!!.sorted)
        val broken = listOf(
            quick.replace("[0,-1]", "[0,2]"),
            quick.replace("[0,-1]", "[0,-1,0,0,1]"),
            quick.replace("\"history\":[]", "\"history\":[[0,1,0]]"),
            quick.replace("\"tiers\":2", "\"tiers\":3"),
            quick.replace("\"sorted\":[0,-1],", ""),
            quick.replace(""","into":["s","a"]""", ""),
        )
        broken.forEach { assertNull(it, SharedGameJson.decode(it)) }
        val edges = """{"kind":"edges","count":3,"seed":7,"refine":false,"ids":["a","b","c"],"history":[],"round":0,"startedAt":5,"tiers":2,"groups":[2,1],"into":["s","a"]}"""
        assertEquals(listOf(2, 1), SharedGameJson.decode(edges)!!.spec.groups)
        assertNull(SharedGameJson.decode(edges.replace("[2,1]", "[2,2]")))
        assertNull(SharedGameJson.decode(edges.replace("edges", "place").replace("\"count\":3", "\"count\":2").replace(",\"c\"]", "]")))
    }
}
