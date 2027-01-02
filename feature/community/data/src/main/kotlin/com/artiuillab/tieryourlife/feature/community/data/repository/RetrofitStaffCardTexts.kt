package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.feature.community.data.remote.api.CommunityApi
import com.artiuillab.tieryourlife.feature.community.data.remote.api.ListNotesApi
import com.artiuillab.tieryourlife.feature.community.domain.model.StaffCardText
import com.artiuillab.tieryourlife.feature.community.domain.model.staffText
import com.artiuillab.tieryourlife.feature.community.domain.repository.StaffCardTexts
import java.io.IOException
import javax.inject.Inject

/** Reads the list and its words apart, as the server gives them, and puts each text on its card. */
internal class RetrofitStaffCardTexts @Inject constructor(
    private val lists: CommunityApi,
    private val notes: ListNotesApi,
) : StaffCardTexts {

    override suspend fun of(listId: String): Result<List<StaffCardText>> = runSuspendCatching {
        // As the service reads it: staff looking is nobody opening the list.
        val list = lists.starter(listId).toDomain()
        val answer = notes.read(listId)
        // Changed between the two: the places may be another version's.
        if (answer.notes.isNotEmpty() && list.noted?.version != answer.version) throw IOException("The list changed while it was read")
        answer.notes.mapNotNull { list.staffText(it.at, it.text) }
    }
}
