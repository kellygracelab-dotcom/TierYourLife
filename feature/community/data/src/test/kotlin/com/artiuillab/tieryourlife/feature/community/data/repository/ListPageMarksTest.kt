package com.artiuillab.tieryourlife.feature.community.data.repository

import com.artiuillab.tieryourlife.feature.community.data.remote.dto.PublishedListDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A list's own page reads the marks its answer carries (QA A2, 17.12). */
class ListPageMarksTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun opened(marks: String) = json.decodeFromString<PublishedListDto>(
        """{"id":"l1","title":"Dishes","authorName":"Ann","authorUid":"u1"$marks}""",
    ).toDomain().summary

    @Test
    fun `a Staff pick and a Featured list say so on their page`() {
        assertTrue(opened(""","staffPick":true""").staffPick)
        assertTrue(opened(""","featured":true""").featured)
    }

    @Test
    fun `a list without marks has none`() {
        val plain = opened("")
        assertFalse(plain.staffPick)
        assertFalse(plain.featured)
    }
}
