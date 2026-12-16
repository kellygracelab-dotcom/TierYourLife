package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.usage.Usage
import com.artiuillab.tieryourlife.core.usage.boardMade
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierListDisplayMode
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * A board New list made: kept at its first real change, removed when left as
 * it came, so no empty list stays behind or reaches the account.
 */
internal class NewListDraft(
    private val tierListId: Long,
    private val repository: TierRepository,
    private val usage: Usage,
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<TierDetailScreenState>,
    private val shown: () -> TierList?,
) {
    /** As New list made it, to tell the first real change by. */
    private var asMade: TierList? = null

    /** Waited for on the way out: a board left before it was kept would stay a draft and go with the next New list. */
    private var keeping: Job? = null

    private val untouched get() = screen.value.untouchedDraft

    fun leave(then: () -> Unit) {
        val keeping = keeping
        if (!untouched && keeping?.isActive != true) return then()
        scope.launch {
            keeping?.join()
            if (untouched) {
                runSuspendCatching {
                    val now = repository.getTierListById(tierListId)
                    val made = asMade
                    if (now != null && made != null && now.asEdited() != made.asEdited()) keep()?.join() else repository.discardDraft(tierListId)
                }.onFailure { Timber.w(it, "Leaving a new list") }
            }
            then()
        }
    }

    fun shown(list: TierList) {
        if (!untouched) return
        val made = asMade ?: return run { asMade = list }
        if (list.asEdited() != made.asEdited()) keep()
    }

    private fun keep(): Job? {
        if (!untouched) return keeping
        screen.update { it.copy(untouchedDraft = false) }
        val ranked = shown()?.displayMode == TierListDisplayMode.FLAT_RANKED
        return scope.launch {
            runSuspendCatching { repository.keepDraft(tierListId) }.onSuccess { usage.boardMade(ranked) }
        }.also { keeping = it }
    }
}

/** What the person made, without the time the database stamped on it. */
private fun TierList.asEdited() = copy(editedAt = null)
