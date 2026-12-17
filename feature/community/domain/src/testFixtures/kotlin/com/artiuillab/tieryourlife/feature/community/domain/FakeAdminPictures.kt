package com.artiuillab.tieryourlife.feature.community.domain

import com.artiuillab.tieryourlife.feature.community.domain.model.PictureChange
import com.artiuillab.tieryourlife.feature.community.domain.model.PictureLook
import com.artiuillab.tieryourlife.feature.community.domain.model.Topic
import com.artiuillab.tieryourlife.feature.community.domain.repository.AdminPictures

/** Topics by section, looks by address, and every change kept for the test to read. */
class FakeAdminPictures(
    var topics: Map<String, List<Topic>> = emptyMap(),
    var looks: Map<String, PictureLook?> = emptyMap(),
    var changeAnswer: Result<Unit> = Result.success(Unit),
) : AdminPictures {
    val asked = mutableListOf<List<String>>()
    val sectionChanges = mutableListOf<Pair<String, PictureChange>>()
    val topicChanges = mutableListOf<Pair<String, PictureChange>>()

    override suspend fun topicsOf(section: String): Result<List<Topic>> = Result.success(topics[section].orEmpty())

    override suspend fun lookAt(urls: List<String>): Result<Map<String, PictureLook?>> {
        asked += urls
        return Result.success(urls.associateWith { looks[it] })
    }

    override suspend fun changeSection(id: String, change: PictureChange): Result<Unit> {
        sectionChanges += id to change
        return changeAnswer
    }

    override suspend fun changeTopic(id: String, change: PictureChange): Result<Unit> {
        topicChanges += id to change
        return changeAnswer
    }
}
