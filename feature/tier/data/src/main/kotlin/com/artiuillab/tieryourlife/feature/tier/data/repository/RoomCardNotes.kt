package com.artiuillab.tieryourlife.feature.tier.data.repository

import com.artiuillab.tieryourlife.feature.tier.data.local.dao.CardNoteDao
import com.artiuillab.tieryourlife.feature.tier.domain.repository.CardNotes
import javax.inject.Inject

class RoomCardNotes internal constructor(
    private val dao: CardNoteDao,
    private val owner: suspend () -> String?,
    private val nowMillis: () -> Long,
) : CardNotes {

    @Inject constructor(dao: CardNoteDao, ownership: BoardOwnership) : this(dao, ownership::current, System::currentTimeMillis)

    override suspend fun keep(itemId: Long, text: String, seen: String): String = dao.keep(itemId, text, seen, nowMillis())

    override suspend fun any(): Boolean = dao.any(owner())
}
