package com.artiuillab.tieryourlife.feature.tier.data.sync

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishError
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishRefused
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import com.artiuillab.tieryourlife.feature.tier.data.local.entity.PictureSyncEntity
import com.artiuillab.tieryourlife.feature.tier.data.local.image.MAX_ACCOUNT_PICTURE_BYTES
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.domain.repository.UploadAllowance
import com.artiuillab.tieryourlife.feature.tier.domain.repository.budget
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PictureRestore
import com.artiuillab.tieryourlife.feature.tier.domain.sync.PicturesArrived
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A card's own picture, to the account and back. Neither direction keeps a
 * queue: what still has to go is read off what is already there, so a run
 * that dies halfway leaves nothing to repair.
 */
@Singleton
class PictureSync @Inject constructor(
    private val dao: BoardSyncDao,
    private val images: TierImageStore,
    private val vault: Pictures,
    private val preferences: AppPreferences,
    private val connection: Connection,
    private val allowance: UploadAllowance,
) : PictureRestore {

    constructor(dao: BoardSyncDao, images: TierImageStore, vault: Pictures, preferences: AppPreferences, connection: Connection) :
        this(dao, images, vault, preferences, connection, UploadAllowance.None)

    private val _restoring = MutableStateFlow(PictureRestore.Progress.Idle)
    override val restoring: StateFlow<PictureRestore.Progress> = _restoring.asStateFlow()

    private val toldTooLarge = ConcurrentHashMap.newKeySet<String>()

    /**
     * A picture that will not go stays unrecorded, so the next run tries
     * again; recording it would lose it quietly. [stopped] is asked between
     * pictures, and the rest wait for the next run.
     */
    suspend fun push(account: String, stopped: () -> Boolean = { false }) {
        // Pictures cost data allowance; boards are text and go regardless.
        if (preferences.picturesOnWifiOnly() && !connection.unmetered()) {
            Timber.d("Pictures are waiting for Wi-Fi")
            return
        }
        val sent = dao.sentPictureIds(account).toSet()
        val here = (dao.imageUrlsOf(account) + dao.coverUrlsOf(account)).mapNotNull(images::pictureIdOf).distinct()

        val waiting = here.filterNot { it in sent || tooLarge(it) }
        for (pictureId in withinToday(waiting)) {
            if (stopped()) return
            val bytes = images.read(pictureId) ?: continue
            if (vault.put(account, pictureId, bytes)) {
                dao.rememberPicture(PictureSyncEntity(account, pictureId, System.currentTimeMillis()))
            } else {
                Timber.d("Picture %s did not go up; it will be tried again", pictureId)
            }
        }
    }

    /**
     * As many of [waiting] as may go up today: the server removes every upload past the day's limit after it
     * lands, and the card would lose its picture everywhere. The rest stay unrecorded and go another day.
     */
    private suspend fun withinToday(waiting: List<String>): List<String> {
        if (waiting.isEmpty()) return waiting
        val budget = allowance.ask(null).budget()
        if (budget < waiting.size) Timber.i("%d pictures wait for tomorrow's uploads", waiting.size - budget)
        return waiting.take(budget)
    }

    /** The account's folder refuses it every time; said once a run of the app, not on every sync. */
    private fun tooLarge(pictureId: String): Boolean {
        if (images.sizeOf(pictureId) < MAX_ACCOUNT_PICTURE_BYTES) return false
        if (toldTooLarge.add(pictureId)) Timber.w("Picture %s is too large for the account; it stays on this phone", pictureId)
        return true
    }

    /**
     * Now, whatever the Wi-Fi rule says: publishing is a button somebody
     * pressed, and blank tiles in the feed would be a failure with no visible
     * reason. Answers with what is up.
     */
    suspend fun sendNow(account: String, pictureIds: List<String>): Set<String> {
        if (pictureIds.isEmpty()) return emptySet()
        val sent = dao.sentPictureIds(account).toMutableSet()

        withinToday(pictureIds.filterNot { it in sent }).forEach { pictureId ->
            val bytes = images.read(pictureId) ?: return@forEach
            // Storage would keep trying for the whole wait with no network at all (QA 15.12, D-A5).
            if (!connection.online()) throw noConnection()
            val went = withTimeoutOrNull(sendNowWithinMs) { vault.put(account, pictureId, bytes) } ?: throw pictureStuck()
            if (went) {
                dao.rememberPicture(PictureSyncEntity(account, pictureId, System.currentTimeMillis()))
                sent += pictureId
            } else {
                Timber.d("Picture %s did not go up before publishing", pictureId)
            }
        }
        return pictureIds.filterTo(mutableSetOf()) { it in sent }
    }

    /**
     * Storage tries one upload for ten minutes, and Update said nothing all that while (QA 15.12, N5).
     * Without a network it is a lost connection, which the publish waits out and sends again with the
     * same key; with one, Update says it could not, and the board keeps its edits for another try.
     */
    private fun pictureStuck(): Exception = if (connection.online()) PublishRefused(PublishError.Unknown) else noConnection()

    private fun noConnection() = IOException("A picture waits for a connection")

    /** How long a publish waits for one picture. Shorter in tests. */
    internal var sendNowWithinMs: Long = SEND_NOW_WITHIN_MS

    /** A picture the server put in the account's folder, onto this phone; already up there, so never sent back. */
    suspend fun bringHome(account: String, pictureId: String): String? {
        if (images.holds(pictureId)) return images.pathFor(pictureId)
        val bytes = vault.get(account, pictureId) ?: return null
        val path = images.write(pictureId, bytes)
        dao.rememberPicture(PictureSyncEntity(account, pictureId, System.currentTimeMillis()))
        return path
    }

    /**
     * What a new phone looks like: boards arrive in one request, pictures take
     * as long as they take, and until then a tile shows its title. [wanted] is
     * in the order they should come ([picturesToRestore]), each once however
     * many cards show it.
     */
    suspend fun pull(account: String, wanted: List<String>, stopped: () -> Boolean = { false }) {
        val allowed = !preferences.picturesOnWifiOnly() || connection.unmetered()
        val missing = if (allowed) wanted.distinct().filterNot(images::holds) else emptyList()
        if (missing.isEmpty()) {
            _restoring.value = PictureRestore.Progress.Idle
            return
        }

        val waiting = ConcurrentLinkedQueue(missing)
        _restoring.value = PictureRestore.Progress(done = 0, total = missing.size)
        // A write that throws halfway must not leave the banner up until the app is killed.
        try {
            coroutineScope {
                repeat(DOWNLOADS_AT_ONCE) {
                    launch {
                        while (!stopped()) {
                            restore(account, waiting.poll() ?: break)
                            _restoring.update { it.copy(done = it.done + 1) }
                        }
                    }
                }
            }
        } finally {
            _restoring.value = PictureRestore.Progress.Idle
        }
    }

    /**
     * One that will not come is left for the next run. One that will not be
     * written ends this run: the phone is out of room, and the rest would be
     * downloaded for nothing.
     */
    private suspend fun restore(account: String, pictureId: String) {
        val bytes = runSuspendCatching { vault.get(account, pictureId) }
            .onFailure { Timber.w(it, "A picture did not come down") }
            .getOrNull() ?: return
        val path = images.write(pictureId, bytes)
        // Already up there, so it never needs sending back.
        dao.rememberPicture(PictureSyncEntity(account, pictureId, System.currentTimeMillis()))
        PicturesArrived.tell(path)
    }
}

/** As many as the Storage SDK runs together; more would only wait in its queue. At most 4 MB each in memory. */
internal const val DOWNLOADS_AT_ONCE = 3

private const val SEND_NOW_WITHIN_MS = 45_000L
