package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** QA 15.12 (N5): Update waited minutes on a picture that could not go up, with nothing said. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PictureSendNowWaitTest : SyncEngineBench() {

    private class Stuck : Pictures {
        val tried = mutableListOf<String>()
        var cancelled = 0

        override suspend fun put(owner: String, pictureId: String, bytes: ByteArray): Boolean {
            tried += pictureId
            try {
                awaitCancellation()
            } finally {
                cancelled++
            }
        }

        override suspend fun get(owner: String, pictureId: String): ByteArray? = null
    }

    @Test
    fun aPictureThatCannotGoUp_isGivenUpSoon_andTheRestAreNotTried() = runBlocking<Unit> {
        images.write("first", byteArrayOf(1))
        images.write("second", byteArrayOf(2))
        val vault = Stuck()
        val pictures = PictureSync(dao, images, vault, FakeAppPreferences(), Unmetered).apply { sendNowWithinMs = 200 }

        val startedAt = System.currentTimeMillis()
        val sent = pictures.sendNow((FakeAccountRepository.signedIn as Account.SignedIn).recordKey, listOf("first", "second"))

        assertTrue(sent.isEmpty())
        assertEquals(listOf("first"), vault.tried)
        assertEquals(1, vault.cancelled)
        assertTrue(System.currentTimeMillis() - startedAt < 5_000)
    }
}
