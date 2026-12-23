package com.artiuillab.tieryourlife.feature.play.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.max
import kotlin.random.Random

/** [groupsOf] gives up early on splits that cannot win; the search that tries them all must agree with it. */
class GroupsOfTest {
    @Test
    fun theShortSearch_findsWhatTheFullOneDoes() {
        val random = Random(23)
        repeat(300) { round ->
            val size = random.nextInt(2, 40)
            // Every third set has many equal values, where only the tie rule decides.
            val values = List(size) { if (round % 3 == 0) random.nextInt(5) / 4.0 else roundNine(random.nextDouble()) }.sortedDescending()
            for (count in 1..size) assertEquals("$values into $count", fullSearch(values, count), groupsOf(values, count))
        }
    }

    /** Seconds a duel before; a stuck search fails here instead of hanging the job. */
    @Test(timeout = 60_000)
    fun aWholeQuickSort_ofFourHundredInTheFirstTier_ends() {
        val spec = GameSpec(GameKind.Quick, 400, seed = 7, tiers = 5)
        val sorted = List(400) { 0 }
        val history = mutableListOf<Outcome>()
        while (true) {
            val (first, second) = nextPair(spec, history, sorted) ?: break
            history += Outcome(first, second, max(first, second))
        }
        assertEquals(400, quickResult(spec, history, sorted).first().size)
    }

    private fun fullSearch(values: List<Double>, count: Int): List<IntRange> {
        val n = values.size
        val sums = values.runningFold(0.0) { sum, value -> sum + value }
        val squares = values.runningFold(0.0) { sum, value -> sum + value * value }
        fun spread(from: Int, to: Int): Double {
            val sum = sums[to + 1] - sums[from]
            return max(0.0, squares[to + 1] - squares[from] - sum * sum / (to - from + 1))
        }
        val cost = Array(count + 1) { DoubleArray(n) }
        val start = Array(count + 1) { IntArray(n) }
        for (i in 0 until n) cost[1][i] = spread(0, i)
        for (groups in 2..count) {
            for (i in groups - 1 until n) {
                val options = (groups - 1..i).map { s -> cost[groups - 1][s - 1] + spread(s, i) }
                cost[groups][i] = options.min()
                start[groups][i] = groups - 1 + options.indexOf(options.min())
            }
        }
        var end = n - 1
        return (count downTo 1).map { groups ->
            val from = if (groups == 1) 0 else start[groups][end]
            (from..end).also { end = from - 1 }
        }.reversed()
    }
}
