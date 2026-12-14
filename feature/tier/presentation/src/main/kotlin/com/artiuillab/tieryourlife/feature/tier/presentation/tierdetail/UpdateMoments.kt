package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.tier.board.components.rows.UpdateDone
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

/**
 * An Update's quiet parts (Designer and Proxy, 14.12.2026): what it came to,
 * said on its button for a moment, and the base of a list out without one.
 */
internal class UpdateMoments(
    private val scope: CoroutineScope,
    private val community: CommunityRepository,
    private val repository: TierRepository,
    private val show: (UpdateDone?) -> Unit,
) {
    private var shown: Job? = null

    /** ✓ Updated, or Up to date when the list said so already; then the button gives way. */
    fun done(done: UpdateDone) {
        shown?.cancel()
        show(done)
        shown = scope.launch {
            delay(DONE_SHOWN_MS)
            show(null)
        }
    }

    /**
     * A board out as a list that does not know its base (moved between
     * phones before the account kept it) asks once, quietly: an Update with
     * no base is answered «unchanged» with the base to keep when the board
     * says what the list says, and is never written. Anything else is kept
     * to itself until its author presses Update. The account's copy takes
     * the base up with the next sync.
     */
    fun learnBase(list: TierList, owner: String?, going: Boolean) {
        val asking = owner != null && !going && baseUnknown(list)
        if (!asking || !asked.add(list.uid)) return
        scope.launch {
            val base = runSuspendCatching { community.learnBase(list, checkNotNull(owner)) }.getOrNull() ?: return@launch
            runSuspendCatching { repository.setPublishedRevision(list.id, base) }.onFailure { Timber.w(it, "Keeping the learned base failed") }
        }
    }

    private fun baseUnknown(list: TierList): Boolean = list.publishedId != null && list.publishedRevision == null && list.uid.isNotBlank()

    private companion object {
        const val DONE_SHOWN_MS = 2_000L

        /** Boards whose base was asked for in this process: once is enough. */
        val asked: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }
}
