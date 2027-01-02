package com.artiuillab.tieryourlife.feature.account.data.settings

import com.artiuillab.tieryourlife.core.logging.runSuspendCatching
import com.artiuillab.tieryourlife.core.settings.ColourChoice
import com.artiuillab.tieryourlife.core.settings.ColourSetting
import com.artiuillab.tieryourlife.core.settings.NoteCornerChoice
import com.artiuillab.tieryourlife.core.settings.NoteCornerSetting
import com.artiuillab.tieryourlife.feature.account.data.remote.ColourDto
import com.artiuillab.tieryourlife.feature.account.data.remote.ColourWriteDto
import com.artiuillab.tieryourlife.feature.account.data.remote.NoteCornerDto
import com.artiuillab.tieryourlife.feature.account.data.remote.NoteCornerWriteDto
import com.artiuillab.tieryourlife.feature.account.data.remote.SettingsApi
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The colour follows the account (CONTRACT.md, boards, Settings). At start, after each sign-in and when the app
 * comes back on screen (at most once a [REREAD_AFTER_MS]) the account's colour is read: taken when it changed
 * later than this device's, else this device's goes up. Each choice made here goes up at once; when the account
 * kept a later one, that one is shown. A guest's stays on the device. The folded corner of a card with the person's
 * own words ([NoteCornerChoice]) goes the same way.
 */
@Singleton
class ColourSync internal constructor(
    private val api: SettingsApi,
    private val colour: ColourChoice,
    private val corner: NoteCornerChoice,
    private val accounts: AccountRepository,
    private val signIns: Flow<String>,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {

    @Inject
    constructor(api: SettingsApi, colour: ColourChoice, corner: NoteCornerChoice, accounts: AccountRepository) : this(
        api,
        colour,
        corner,
        accounts,
        accounts.account.filterIsInstance<Account.SignedIn>().map { it.recordKey }.distinctUntilChanged(),
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
    )

    private val mutex = Mutex()
    private val lastRead = AtomicLong(Long.MIN_VALUE / 2)

    fun start() {
        scope.launch { signIns.collect { read() } }
        scope.launch { colour.chosen.collect { chosen -> quietly("Keeping the colour") { keep(chosen) } } }
        scope.launch { corner.chosen.collect { chosen -> quietly("Keeping the corner") { keep(chosen) } } }
    }

    /** The app is on screen again: a colour chosen on the site meanwhile shows without a restart (QA D4, 19.11). */
    fun backOnScreen() {
        if (now() - lastRead.get() < REREAD_AFTER_MS) return
        scope.launch { read() }
    }

    private suspend fun read() {
        lastRead.set(now())
        quietly("Reading the account's settings") { meet() }
    }

    /** Whichever of the account's choice and this device's changed later becomes both. */
    internal suspend fun meet() = mutex.withLock {
        if (accounts.current() !is Account.SignedIn) return@withLock
        val settings = api.settings()
        meetColour(settings.colour?.toSetting())
        meetCorner(settings.noteCorner?.toSetting())
    }

    private suspend fun meetColour(theirs: ColourSetting?) {
        val mine = colour.current.value
        when {
            theirs != null && (mine == null || theirs.changedAt > mine.changedAt) -> colour.adopt(theirs)
            mine != null && mine != theirs -> write(mine)
        }
    }

    private suspend fun meetCorner(theirs: NoteCornerSetting?) {
        val mine = corner.current.value
        when {
            theirs != null && (mine == null || theirs.changedAt > mine.changedAt) -> corner.adopt(theirs)
            mine != null && mine != theirs -> write(mine)
        }
    }

    internal suspend fun keep(chosen: NoteCornerSetting) = mutex.withLock {
        if (accounts.current() is Account.SignedIn) write(chosen)
    }

    private suspend fun write(setting: NoteCornerSetting) {
        val answer = api.keepNoteCorner(NoteCornerWriteDto(setting.shown, setting.changedAt))
        if (!answer.landed) corner.adopt(answer.toSetting())
    }

    internal suspend fun keep(chosen: ColourSetting) = mutex.withLock {
        if (accounts.current() is Account.SignedIn) write(chosen)
    }

    private suspend fun write(setting: ColourSetting) {
        val answer = api.keepColour(ColourWriteDto(setting.name, setting.hue, setting.changedAt))
        if (!answer.landed) colour.adopt(answer.toSetting())
    }

    private suspend fun quietly(what: String, block: suspend () -> Unit) {
        runSuspendCatching { block() }.onFailure { e ->
            when (e) {
                // Offline: the next sign-in or start meets again, and the device keeps what it shows.
                is IOException -> Timber.i(e, "$what waits for the network")
                // A guest's 403, an erased account's 401: the colour stays on the device.
                is HttpException -> Timber.w(e, "$what: the account did not take it")
                else -> Timber.w(e, what)
            }
        }
    }
}

private const val REREAD_AFTER_MS = 30_000L

private fun ColourDto.toSetting() = ColourSetting(name = name, hue = hue, changedAt = changedAt)

private fun NoteCornerDto.toSetting() = NoteCornerSetting(shown = shown, changedAt = changedAt)
