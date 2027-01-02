package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText

/** Every shown text of a new or a reported list, for staff to read before they decide. */
fun interface StaffCardTexts {
    suspend fun of(listId: String): Result<List<StaffCardText>>
}
