package com.artiuillab.tieryourlife.core.settings

/**
 * What a publish of [id] said of its standing. Publishing again ends any
 * refusal: the server stops telling it from then on.
 */
fun AppPreferences.notePublished(id: String, awaitingApproval: Boolean, updateUnderReview: Boolean) {
    setAwaitingApproval(awaitingApproval().with(id, awaitingApproval))
    setUpdatesUnderReview(updatesUnderReview().with(id, updateUnderReview))
    refusedUpdates().takeIf { id in it }?.let { setRefusedUpdates(it - id) }
}

private fun Set<String>.with(id: String, present: Boolean) = if (present) this + id else this - id
