package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.theme.messages.UserMessages
import com.artiuillab.tieryourlife.core.theme.messages.guard
import com.artiuillab.tieryourlife.feature.tier.domain.model.RemovedTierItem
import com.artiuillab.tieryourlife.feature.tier.domain.repository.TierRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import timber.log.Timber

/** Cards deleted from the board: gone for good, what each was kept until the snackbar's Undo is used or let go. */
internal class RemovedCards(
    private val repository: TierRepository,
    private val scope: CoroutineScope,
    private val messages: UserMessages,
    private val reload: suspend () -> Unit,
) {
    private val removed = mutableMapOf<Long, Deferred<RemovedTierItem?>>()

    fun delete(itemId: Long) {
        removed[itemId] = scope.async {
            var card: RemovedTierItem? = null
            messages.guard("Deleting an item") { card = repository.deleteTierItem(itemId) }
            reload()
            card
        }
    }

    fun restore(itemId: Long) {
        val removal = removed.remove(itemId) ?: return
        scope.launch {
            val card = removal.await() ?: return@launch
            messages.guard("Restoring an item") { repository.restoreTierItem(card) }
            reload()
        }
    }

    fun forget(itemId: Long) {
        val removal = removed.remove(itemId) ?: return
        scope.launch {
            val card = removal.await() ?: return@launch
            // Nothing on screen changes, so a failure here is not the person's to hear about.
            runSuspendCatching { repository.forgetRemovedTierItem(card) }
                .onFailure { Timber.w(it, "Letting go of a removed item's picture failed") }
        }
    }
}
