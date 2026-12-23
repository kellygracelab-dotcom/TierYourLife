package com.artiuillab.tieryourlife.feature.community.presentation.list

import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRanking
import com.artiuillab.tieryourlife.feature.community.domain.repository.UnsavedRankings

/** What stays on the device between two openings of a list, by list and account. */
internal class FakeUnsavedRankings : UnsavedRankings {
    val kept = mutableMapOf<Pair<String, String?>, UnsavedRanking>()

    override suspend fun read(listId: String, owner: String?): UnsavedRanking? = kept[listId to owner]

    override fun keep(listId: String, owner: String?, ranking: UnsavedRanking?) {
        if (ranking == null) kept -= listId to owner else kept[listId to owner] = ranking
    }
}
