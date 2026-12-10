package com.artiuillab.tieryourlife.feature.tier.data.sync

import android.database.sqlite.SQLiteException
import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.settings.AppPreferences
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import com.artiuillab.tieryourlife.feature.tier.data.local.image.TierImageStore
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardRemoval
import com.artiuillab.tieryourlife.feature.tier.data.remote.api.BoardsApi
import com.artiuillab.tieryourlife.feature.tier.data.remote.dto.KeptBoardSummaryDto
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupSettings
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupStop
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardBackup
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** The switch is the signed-in account's own: off for one says nothing about the next. */
@Singleton
class RoomBoardBackup @Inject constructor(
    private val preferences: AppPreferences,
    private val dao: BoardSyncDao,
    private val images: TierImageStore,
    private val api: BoardsApi,
    private val accounts: AccountRepository,
    private val lock: SyncLock,
) : BoardBackup {

    override suspend fun settings(): BackupSettings {
        val bytes = storedBytes()
        preferences.setLastKnownStoredBytes(bytes)
        return settingsNow().copy(storedBytes = bytes)
    }

    override fun settingsNow(): BackupSettings {
        val account = signedInAs()
        return BackupSettings(
            on = account?.let(preferences::backUpBoards) ?: false,
            picturesOnWifiOnly = preferences.picturesOnWifiOnly(),
            storedBytes = preferences.lastKnownStoredBytes(),
            lastSyncedAtMs = preferences.lastSyncedAtMs(),
            refusal = account?.let { backupRefusalOf(preferences.boardRefusal(it)) },
        )
    }

    override fun setPicturesOnWifiOnly(wifiOnly: Boolean) {
        preferences.setPicturesOnWifiOnly(wifiOnly)
    }

    override fun start() {
        signedInAs()?.let { account -> preferences.setBackUpBoards(account, true) }
    }

    /**
     * Off means gone: every board becomes a marker and every picture leaves
     * the sent record. Nothing local is touched, and turning it back on sends
     * everything again: with the records gone, a marker is written over. The
     * switch goes off only once the copy is gone: off stops every sync, so
     * nothing would ever finish a delete left halfway. Only the signed-in
     * account's rows: the rest are other accounts' boards. Not while a run is
     * under way: it would send back up what was just deleted.
     */
    override suspend fun stopAndDelete(): BackupStop = lock.ahead {
        val account = signedInAs() ?: return@ahead BackupStop.Failed
        try {
            // "Your lists stay here" holds only for what is here: a list another
            // device sent, or a newer version of one, waits for the next run.
            val live = liveInAccount(account)
            if (!allHere(account, live)) return@ahead BackupStop.NotAllHere
            // Each record goes with its board, so one left halfway is sent
            // back up by the next run rather than read as a delete.
            live.forEach { board ->
                api.forget(board.uid, BoardRemoval.CLOUD, ExpectedUser(account))
                dao.forget(account, board.uid)
            }
            dao.syncRecordsOf(account).forEach { record -> dao.forget(account, record.listUid) }
            dao.forgetPicturesOf(account)
            preferences.setLastSyncedAtMs(null)
            preferences.setBoardRefusal(account, null)
            preferences.setBackUpBoards(account, false)
            BackupStop.Stopped
        } catch (e: IOException) {
            Timber.w(e, "Could not delete every kept board; backup stays on")
            BackupStop.Failed
        } catch (e: HttpException) {
            Timber.w(e, "The account would not delete every kept board; backup stays on")
            BackupStop.Failed
        } catch (e: SQLiteException) {
            Timber.w(e, "This phone could not read or write its boards; backup stays on")
            BackupStop.Failed
        }
    }

    private suspend fun liveInAccount(account: String): List<KeptBoardSummaryDto> {
        val live = mutableListOf<KeptBoardSummaryDto>()
        var after: String? = null
        do {
            val page = api.index(ExpectedUser(account), after)
            page.boards.filterNot { it.deleted }.forEach { live += it }
            after = page.next
        } while (after != null)
        return live
    }

    /** Every live board is on this phone, at the revision the account holds or later. */
    private suspend fun allHere(account: String, live: List<KeptBoardSummaryDto>): Boolean {
        val here = dao.boardsOf(account).mapTo(mutableSetOf()) { it.uid }
        val agreed = dao.syncRecordsOf(account).associate { it.listUid to it.revision }
        return live.all { board -> board.uid in here && (agreed[board.uid] ?: -1) >= board.revision }
    }

    private fun signedInAs(): String? = (accounts.current() as? Account.SignedIn)?.recordKey

    /** Measured from the files this phone sent, not asked of Storage: same answer, no connection needed. */
    private suspend fun storedBytes(): Long {
        val account = signedInAs() ?: return 0L
        return dao.sentPictureIds(account).sumOf { pictureId -> images.sizeOf(pictureId) }
    }
}
