package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.feature.tier.data.local.entity.TierListEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Backend's shared vectors (`play-fingerprint-vectors.json`, copied unchanged
 * from tieryourlife-proxy functions/test): the game inside a board's fingerprint.
 */
class PlayFingerprintVectorsTest {

    private val cases = Json.parseToJsonElement(
        checkNotNull(javaClass.classLoader?.getResource("play-fingerprint-vectors.json")).readText(),
    ).jsonObject.getValue("cases").jsonArray.map { it.jsonObject }

    private fun Map<String, JsonElement>.text(key: String) = getValue(key).jsonPrimitive.content

    @Test
    fun `every game is written and hashed as the server does`() {
        cases.forEach { case ->
            val game = case.getValue("game").toString()
            val board = TierListEntity(id = 1, title = "T", displayMode = "WRAP", uid = "u", play = game)
            assertEquals(case.text("about"), case.text("canonical"), BoardFingerprint.canonicalPlay(game))
            assertEquals(case.text("about"), case.text("sha256"), BoardFingerprint.of(board, emptyList(), emptyList()) { null })
        }
    }

    @Test
    fun `a card sorted makes a game newer, as a duel does`() {
        val quick = cases.map { it.getValue("game").toString() }.filter { "\"quick\"" in it }
        assertEquals(Pick.OURS, newerGame(quick[1], quick[0]))
        assertEquals(Pick.THEIRS, newerGame(quick[1], quick[2]))
    }
}
