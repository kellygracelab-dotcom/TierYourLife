package com.artiuillab.tieryourlife.feature.tier.domain.model

/**
 * The board holds [TierList.MAX_CARDS] cards, as many as the account keeps:
 * [added] of the new ones went in before it was full, the rest did not.
 */
class BoardFull(val added: Int, val firstAddedId: Long? = null) : Exception("The board holds as many cards as the account keeps")
