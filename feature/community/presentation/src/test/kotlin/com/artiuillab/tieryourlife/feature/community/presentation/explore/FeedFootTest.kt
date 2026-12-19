package com.artiuillab.tieryourlife.feature.community.presentation.explore

import org.junit.Assert.assertEquals
import org.junit.Test

/** Design review of 19.12: the skeletons finish the last row, or make one whole row under a full one. */
class FeedFootTest {

    private fun foot(columns: Int, above: Int = 0) = FeedRetries({}, {}, columns, above)

    @Test
    fun aPhoneWithAFullLastRow_getsOneWholeRow() = assertEquals(2, foot(columns = 2).skeletonsAfter(cards = 20))

    @Test
    fun aPhoneWithOneCardInTheLastRow_getsOneMore() = assertEquals(1, foot(columns = 2).skeletonsAfter(cards = 21))

    @Test
    fun aTabletOnlyFinishesItsRow() = assertEquals(2, foot(columns = 4).skeletonsAfter(cards = 2))

    @Test
    fun featuredAndNewCountAsCardsBeforeTheLists() = assertEquals(4, foot(columns = 4, above = 3).skeletonsAfter(cards = 5))
}
