package com.artiuillab.tieryourlife.feature.community.data.remote

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.OwnCardsDto

/** The list a `410 LINK_OFF` link was of, while everybody may open it. */
internal fun Throwable.proxyListId(): String? = codedRefusal()?.listId

/** One's own cards as another device kept them since, which a `409 OWN_CARDS_GONE` names while they are there. */
internal fun Throwable.proxyOwnCards(): OwnCardsDto? = codedRefusal()?.ownCards
