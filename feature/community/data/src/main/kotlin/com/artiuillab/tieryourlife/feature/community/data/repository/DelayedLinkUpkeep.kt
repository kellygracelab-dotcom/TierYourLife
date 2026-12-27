package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PlacingVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinkUpkeep
import com.artiuillab.tieryourlife.feature.community.domain.repository.RankingLinks
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierItem
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** After the last move: a run of moves is one request. */
private const val PAUSE_MS = 10_000L

/** In the app's own scope: the last placing goes after its screen is gone. */
@Singleton
internal class DelayedLinkUpkeep(
    private val links: RankingLinks,
    private val accounts: AccountRepository,
    private val scope: CoroutineScope,
) : RankingLinkUpkeep {

    @Inject
    constructor(links: RankingLinks, accounts: AccountRepository) : this(links, accounts, CoroutineScope(SupervisorJob() + Dispatchers.Default))

    private class Waiting(val board: TierList, val owner: String?) {
        var pause: Job? = null
    }

    /** Each version of a placing apart: what one waits to say is not another's. */
    private data class Placing(val listId: String, val from: PlacingVersion)

    private val waiting = mutableMapOf<Placing, Waiting>()

    override val said = MutableSharedFlow<String>()

    override fun changed(board: TierList, listId: String, from: PlacingVersion) {
        val placing = Placing(listId, from)
        val latest = Waiting(board, owner())
        synchronized(waiting) {
            waiting.put(placing, latest)?.pause?.cancel()
            latest.pause = scope.launch {
                links.noteUnsent(listId, from)
                delay(PAUSE_MS)
                // In a job of its own: the next change ends this pause, never what is on its way.
                send(placing)
            }
        }
    }

    override fun saved(board: TierList, listId: String, draft: PlacingVersion.Draft, uid: String) {
        synchronized(waiting) { waiting.keys.filter { it.listId == listId && it.from is PlacingVersion.Draft }.forEach { waiting.remove(it)?.pause?.cancel() } }
        scope.launch {
            links.saved(listId, draft, uid)
            changed(board, listId, PlacingVersion.Copy(uid))
        }
    }

    override fun left(listId: String) = synchronized(waiting) { waiting.keys.filter { it.listId == listId } }.forEach(::send)

    private fun send(placing: Placing) {
        val latest = synchronized(waiting) { waiting.remove(placing) } ?: return
        latest.pause?.cancel()
        // Somebody else signed in meanwhile: it is not their placing.
        if (latest.owner != owner() && latest.owner != null) return
        scope.launch {
            links.noteUnsent(placing.listId, placing.from)
            links.refresh(latest.board, placing.listId, placing.from).onSuccess { said.emit(placing.listId) }
        }
    }

    override suspend fun hasUnsent(listId: String, from: PlacingVersion): Boolean = links.hasUnsent(listId, from)

    override fun renamed(listId: String, before: TierItem, now: TierItem) {
        scope.launch { links.renamed(listId, before, now) }
    }

    private fun owner(): String? = (accounts.current() as? Account.SignedIn)?.recordKey
}
