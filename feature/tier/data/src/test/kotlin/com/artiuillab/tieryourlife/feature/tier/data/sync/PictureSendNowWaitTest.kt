package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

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

    private class Network(private val there: Boolean) : Connection {
        override val available: Flow<Unit> = emptyFlow()
        override fun unmetered() = true
        override fun online() = there
    }

    private val account = (FakeAccountRepository.signedIn as Account.SignedIn).recordKey

    private suspend fun sendStuck(network: Network): Pair<Stuck, Throwable?> {
        images.write("first", byteArrayOf(1))
        images.write("second", byteArrayOf(2))
        val vault = Stuck()
        val pictures = PictureSync(dao, images, vault, FakeAppPreferences(), network).apply { sendNowWithinMs = 200 }
        val failure = runCatching { pictures.sendNow(account, listOf("first", "second")) }.exceptionOrNull()
        return vault to failure
    }

    @Test
    fun onANetwork_aStuckPicture_saysUpdateCouldNotGo_soon() = runBlocking<Unit> {
        val startedAt = System.currentTimeMillis()
        val (vault, failure) = sendStuck(Network(there = true))

        assertEquals(PublishError.Unknown, (failure as PublishRefused).error)
        assertEquals(listOf("first"), vault.tried)
        assertEquals(1, vault.cancelled)
        assertTrue(System.currentTimeMillis() - startedAt < 5_000)
    }

    @Test
    fun withoutANetwork_aStuckPicture_isALostConnection_whichIsWaitedOut() = runBlocking<Unit> {
        val (vault, failure) = sendStuck(Network(there = false))

        assertTrue(failure is IOException)
        assertEquals(1, vault.cancelled)
    }
}
