package com.artiuillab.tieryourlife.feature.tier.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptItemDto
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PictureRestore
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PicturesArrived
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Pictures coming down after a sign-in: several at once, what Your lists shows first, and nothing left on screen after. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PictureRestoreTest : SyncEngineBench() {

    /** Each picture waits until a test lets it through; [lost] never come, [broken] throw. */
    private class Gated(private val lost: Set<String> = emptySet(), private val broken: Set<String> = emptySet()) : Pictures {
        val asked = MutableStateFlow(emptyList<String>())
        private val gates = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

        private fun gate(pictureId: String) = gates.getOrPut(pictureId) { CompletableDeferred() }

        fun let(vararg pictureIds: String) = pictureIds.forEach { gate(it).complete(Unit) }

        suspend fun askedFor(count: Int): List<String> = withTimeout(WAIT_MS) { asked.first { it.size >= count } }

        override suspend fun put(owner: String, pictureId: String, bytes: ByteArray) = true

        override suspend fun get(owner: String, pictureId: String): ByteArray? {
            asked.update { it + pictureId }
            gate(pictureId).await()
            if (pictureId in broken) throw IOException("reset")
            return byteArrayOf(1, 2, 3).takeUnless { pictureId in lost }
        }
    }

    private fun sync(vault: Pictures, connection: Connection = Unmetered, store: TierImageStore = images) =
        PictureSync(dao, store, vault, FakeAppPreferences(), connection)

    private val ids = (1..7).map { "p$it" }

    /** Every step the count takes, in order. */
    private fun CoroutineScope.watch(sync: PictureSync): Pair<List<PictureRestore.Progress>, Job> {
        val steps = CopyOnWriteArrayList<PictureRestore.Progress>()
        return steps to launch(Dispatchers.Unconfined) { sync.restoring.collect { steps += it } }
    }

    @Test
    fun severalComeAtOnce_andNoMoreThanTheLimit() = runBlocking<Unit> {
        val vault = Gated()
        val run = launch(Dispatchers.Default) { sync(vault).pull(someone, ids) }

        assertEquals(DOWNLOADS_AT_ONCE, vault.askedFor(DOWNLOADS_AT_ONCE).size)
        vault.let("p2")
        // One came, and one more is asked for: the slow first does not hold the rest.
        assertEquals("p4", vault.askedFor(DOWNLOADS_AT_ONCE + 1).last())
        assertEquals(DOWNLOADS_AT_ONCE + 1, vault.asked.value.size)

        vault.let(*ids.toTypedArray())
        withTimeout(WAIT_MS) { run.join() }
        assertTrue(ids.all(images::holds))
        assertEquals(ids.toSet(), dao.sentPictureIds(someone).toSet())
    }

    @Test
    fun theCountOnlyGrows_andTheBannerGoes() = runBlocking<Unit> {
        val vault = Gated().apply { let(*ids.toTypedArray()) }
        val sync = sync(vault)
        val (steps, watching) = watch(sync)

        withTimeout(WAIT_MS) { launch(Dispatchers.Default) { sync.pull(someone, ids) }.join() }
        watching.cancelAndJoin()

        val counting = steps.filter { it.total > 0 }
        assertTrue(counting.all { it.total == ids.size })
        assertEquals(counting.map { it.done }.sorted(), counting.map { it.done })
        assertEquals(PictureRestore.Progress.Idle, steps.last())
    }

    @Test
    fun onesThatDoNotCome_leaveTheRestAlone_andAreAskedForNextTime() = runBlocking<Unit> {
        val vault = Gated(lost = setOf("p1"), broken = setOf("p2")).apply { let(*ids.toTypedArray()) }
        val sync = sync(vault)

        withTimeout(WAIT_MS) { sync.pull(someone, ids) }

        assertEquals(ids - "p1" - "p2", ids.filter(images::holds))
        assertEquals(PictureRestore.Progress.Idle, sync.restoring.value)
        withTimeout(WAIT_MS) { sync.pull(someone, ids) }
        assertEquals(listOf("p1", "p2"), vault.asked.value.drop(ids.size).sorted())
    }

    @Test
    fun aPhoneThatCannotKeepThem_endsTheRun_andTheBannerGoes() = runBlocking<Unit> {
        // A file where the folder should be: nothing can be written.
        val store = TierImageStore(directory = File(folder.root, "taken").apply { writeText("x") }, openSource = { null })
        val vault = Gated().apply { let(*ids.toTypedArray()) }
        val sync = sync(vault, store = store)

        val failure = withTimeout(WAIT_MS) { runCatching { sync.pull(someone, ids) }.exceptionOrNull() }

        assertTrue(failure is IOException)
        assertEquals(PictureRestore.Progress.Idle, sync.restoring.value)
    }

    // A sign-out waits for the run: what is on its way lands, and nothing more is asked for.
    @Test
    fun stoppedHalfway_nothingMoreIsAskedFor() = runBlocking<Unit> {
        val vault = Gated()
        var stopped = false
        val sync = sync(vault)
        val run = launch { sync.pull(someone, ids, stopped = { stopped }) }
        val onTheirWay = vault.askedFor(DOWNLOADS_AT_ONCE)

        stopped = true
        vault.let(*ids.toTypedArray())
        withTimeout(WAIT_MS) { run.join() }

        assertEquals(onTheirWay, vault.asked.value)
        assertEquals(PictureRestore.Progress.Idle, sync.restoring.value)
    }

    @Test
    fun aSignOutDuringTheRestore_endsTheRunAfterTheOnesOnTheirWay() = runBlocking<Unit> {
        boards.server["b"] = boardOf("b", cards = ids)
        val vault = Gated()
        val run = launch(Dispatchers.Default) { engine(vault = vault, connection = Unmetered).sync() }
        vault.askedFor(DOWNLOADS_AT_ONCE)

        val signOut = async(start = CoroutineStart.UNDISPATCHED) { lock.ahead { vault.asked.value.size } }
        assertFalse(signOut.isCompleted)
        vault.let(*ids.toTypedArray())

        assertEquals(DOWNLOADS_AT_ONCE, withTimeout(WAIT_MS) { signOut.await() })
        withTimeout(WAIT_MS) { run.join() }
        assertEquals(DOWNLOADS_AT_ONCE, vault.asked.value.size)
    }

    @Test
    fun offWifi_nothingIsAskedFor_andNoBannerShows() = runBlocking<Unit> {
        val vault = Gated()
        val sync = sync(vault, connection = Metered)
        val (steps, watching) = watch(sync)

        sync.pull(someone, ids)
        watching.cancelAndJoin()

        assertTrue(vault.asked.value.isEmpty())
        assertEquals(listOf(PictureRestore.Progress.Idle), steps.toList())
    }

    @Test
    fun aTileWaitingForItsPicture_isToldWhenItComes() = runBlocking<Unit> {
        val vault = Gated()
        val waiting = async(start = CoroutineStart.UNDISPATCHED) { PicturesArrived.await(images.pathFor("p1")) }
        val run = launch(Dispatchers.Default) { sync(vault).pull(someone, listOf("p1", "p2")) }

        vault.let("p2")
        withTimeout(WAIT_MS) { PicturesArrived.await(images.pathFor("p2")) }
        assertFalse(waiting.isCompleted)
        vault.let("p1")

        withTimeout(WAIT_MS) { waiting.await() }
        run.join()
    }

    @Test
    fun whatYourListsShows_comesFirst_andAPictureOnTwoBoardsOnce() = runBlocking<Unit> {
        boards.server["old"] = boardOf("old", cards = (1..8).map { "old-$it" } + "both")
        boards.server["covered"] = boardOf("covered", cards = listOf("covered-1", "both"), cover = "cover")
        val vault = Gated().apply { let("cover", "both", "covered-1", *(1..8).map { "old-$it" }.toTypedArray()) }

        engine(vault = vault, connection = Unmetered).sync()

        val asked = vault.asked.value
        assertEquals(asked.distinct(), asked)
        assertEquals((1..6).map { "old-$it" }.toSet() + "cover", asked.take(7).toSet())
        assertEquals(setOf("old-7", "old-8", "both", "covered-1"), asked.drop(7).toSet())
    }

    // Each arrival used to be written onto the card and dated its board "edited now", which reordered Your lists.
    @Test
    fun picturesArriving_areNoEdit() = runBlocking<Unit> {
        boards.server["b"] = boardOf("b", cards = listOf("p1"), cover = "p2")
        val vault = Gated()
        val run = launch(Dispatchers.Default) { engine(vault = vault, connection = Unmetered).sync() }
        vault.askedFor(2)
        database.openHelper.writableDatabase.execSQL("UPDATE tier_lists SET editedAt = 5")

        vault.let("p1", "p2")
        withTimeout(WAIT_MS) { run.join() }

        assertTrue(images.holds("p1") && images.holds("p2"))
        assertEquals(5L, dao.boardByUid("b")!!.editedAt)
    }

    private fun boardOf(uid: String, cards: List<String>, cover: String? = null) = theirBoard(uid, title = uid, revision = 1).copy(
        coverPictureId = cover,
        items = cards.mapIndexed { index, pictureId ->
            KeptItemDto(uid = "$uid-$index", pictureId = pictureId, tierUid = "$uid-tier", position = index, title = "Card $index")
        },
    )

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
