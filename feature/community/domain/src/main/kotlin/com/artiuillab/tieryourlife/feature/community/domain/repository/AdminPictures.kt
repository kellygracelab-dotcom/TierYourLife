package com.artiuillab.tieryourlife.feature.community.domain.repository

import com.artiuillab.tieryourlife.feature.community.domain.model.PictureChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic

/** The admin's Pictures tab (BRIEF v2, section 3): section pictures are the owner's, topic pictures staff's. */
interface AdminPictures {

    /** Every approved topic of [section], biggest first. */
    suspend fun topicsOf(section: String): Result<List<Topic>>

    /** Each address as the server finds it; null for one it does not keep or cannot read. */
    suspend fun lookAt(urls: List<String>): Result<Map<String, PictureLook?>>

    suspend fun changeSection(id: String, change: PictureChange): Result<Unit>

    suspend fun changeTopic(id: String, change: PictureChange): Result<Unit>
}
