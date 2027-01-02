package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardDto
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Backend's shared vectors (`note-fingerprint-vectors.json`, copied unchanged): the words on cards inside a board's fingerprint. */
class NoteFingerprintVectorsTest {

    private val cases = networkJson.parseToJsonElement(
        checkNotNull(javaClass.classLoader?.getResource("note-fingerprint-vectors.json")).readText(),
    ).jsonObject.getValue("cases").jsonArray.map { it.jsonObject }

    @Test
    fun `every board is hashed as the server does`() {
        assertEquals(7, cases.size)
        cases.forEach { case ->
            val board = networkJson.decodeFromJsonElement<KeptBoardDto>(JsonObject(case.getValue("board").jsonObject + ("revision" to JsonPrimitive(1))))
            val tiers = board.tiers({ "/pictures/$it" })

            val fingerprint = BoardFingerprint.of(
                board.toEntity(id = 1, uid = board.uid, pathFor = { "/pictures/$it" }),
                tiers.map { it.tier },
                tiers.flatMap { it.items },
            ) { path -> path?.substringAfter("/pictures/", "")?.ifEmpty { null } }

            assertEquals(case.getValue("about").jsonPrimitive.content, case.getValue("sha256").jsonPrimitive.content, fingerprint)
        }
    }
}
