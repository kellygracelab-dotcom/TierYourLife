package com.artiuillab.tieryourlife.feature.tier.presentation.tierdetail.components

import com.artiuillab.tieryourlife.feature.community.domain.model.NotesToSend
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedVersion
import com.artiuillab.tieryourlife.feature.community.domain.repository.CarryRequest
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.tier.board.components.compare.CompareWindow
import com.artiuillab.tieryourlife.feature.tier.domain.model.NameAndPicture
import com.artiuillab.tieryourlife.feature.tier.domain.model.TierList
import com.artiuillab.tieryourlife.feature.tier.domain.model.compareLists
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * The published list beside the board, after the server said it changed
 * elsewhere (Designer 14.12.2026): nothing goes until the author chooses
 * «Replace published version», and that goes over the version shown, never a newer one.
 */
internal class UpdateComparison(
    private val carrier: PublishCarrier,
    private val current: () -> TierList?,
    private val owner: () -> String?,
    /** Where the comparison is worked out: once, off the main thread. */
    private val compute: CoroutineDispatcher,
    private val words: (TierList) -> NotesToSend?,
) {
    private val mutable = MutableStateFlow<CompareWindow?>(null)
    val window: StateFlow<CompareWindow?> = mutable.asStateFlow()

    /** The version the window shows, which Replace goes over. */
    private var shown: PublishedVersion? = null

    suspend fun show(version: PublishedVersion, sent: TierList?, unknownBase: Boolean, again: Boolean) {
        val yours = current() ?: sent ?: return
        val comparison = withContext(compute) { compareLists(version.list, yours, NameAndPicture()) }
        shown = version
        mutable.value = CompareWindow(
            comparison = comparison,
            publishedTitle = version.list.title,
            yourTitle = yours.title,
            unknownBase = unknownBase,
            changedAgain = again,
            waitingForReview = version.waitingForReview,
        )
    }

    /**
     * The board as it is now, over the version shown. The window stays until
     * the answer: closed when it went, shown again when the list moved on since.
     */
    fun replace() {
        val version = shown ?: return
        val window = mutable.value ?: return
        val list = current() ?: return
        val who = owner() ?: return
        if (window.replacing || list.id in carrier.going.value) return
        mutable.value = window.copy(replacing = true)
        carrier.send(CarryRequest(list, who, replacing = version.revision, notes = words(list)))
    }

    /** Closed, by any of its ways: nothing is decided and nothing sent. The dot on Update stays. */
    fun close() {
        shown = null
        mutable.value = null
    }
}
