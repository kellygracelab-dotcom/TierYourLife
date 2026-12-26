package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.SharedRanking

/** Placings people send each other by link. */
interface SharedRankings {
    /** Fails with LinkTurnedOff or NoSuchLink where the address will not open; anything else may be tried again. */
    suspend fun open(code: String): Result<SharedRanking>
}
