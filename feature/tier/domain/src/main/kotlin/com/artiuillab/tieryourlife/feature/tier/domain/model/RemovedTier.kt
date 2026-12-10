package com.artiuillab.tieryourlife.feature.tier.domain.model

import java.io.Serializable

/** Only what Undo needs; the cards and pictures themselves stay in the pool. */
data class RemovedTier(
    val label: String,
    val caption: String?,
    val colorLight: String,
    val colorDark: String,
    val position: Int,
    val itemIds: List<Long>,
) : Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}
