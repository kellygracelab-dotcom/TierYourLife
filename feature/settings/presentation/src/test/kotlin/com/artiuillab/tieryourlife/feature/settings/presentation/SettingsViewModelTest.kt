package com.artiuillab.tieryourlife.feature.settings.presentation

import com.artiuillab.tieryourlife.core.settings.ColourChoice
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.core.testing.MainDispatcherRule
import com.artiuillab.tieryourlife.core.testing.firstWithin
import com.artiuillab.tieryourlife.core.theme.messages.UserMessage
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.aistudio.domain.credits.GenerationCredits
import com.artiuillab.tieryourlife.feature.community.domain.FakeAdminWaiting
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import com.artiuillab.tieryourlife.feature.tier.domain.RecordingTierRepository
import com.artiuillab.tieryourlife.feature.tier.domain.lists.TierListsExportStrings
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupSettings
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BackupStop
import com.artiuillab.tieryourlife.feature.tier.domain.sync.BoardBackup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * The settings screen is read the moment it opens, so what it can only learn
 * later must not be allowed to rearrange it under the reader. These pin the
 * two answers that decide whether a row exists at all.
 */
class SettingsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    @Test
    fun theAdminRow_opensWithWhatItSaidLastTime() = runBlocking {
        val viewModel = viewModel(waiting = FakeAdminWaiting(AdminCounts.remembered(4)))

        assertEquals(4, viewModel.state.firstWithin { it.pendingReports != null }.pendingReports)
    }

    // The row is staff's way in. Losing it because the phone was on a train
    // would be a worse answer than a stale number.
    @Test
    fun countsThatCannotBeReached_leaveTheRowWhereItWas() = runBlocking {
        val waiting = FakeAdminWaiting(AdminCounts.remembered(4), answer = Result.failure(IOException("offline")))
        val viewModel = viewModel(waiting = waiting)

        viewModel.loadPendingReports()

        withTimeout(5_000) { while (waiting.asked == 0) delay(10) }
        assertEquals(4, viewModel.state.firstWithin { it.pendingReports != null }.pendingReports)
    }

    // Opening Settings asks even an account not known to be staff: that is how a new moderator finds the row.
    @Test
    fun countsThatAnswer_showTheirTotal() = runBlocking {
        val viewModel = viewModel(waiting = FakeAdminWaiting(answer = Result.success(AdminCounts(reports = 1, awaitingApproval = 2))))

        viewModel.loadPendingReports()

        assertEquals(3, viewModel.state.firstWithin { it.pendingReports != null }.pendingReports)
    }

    // Everyone who is not staff is turned away, and being turned away is the
    // only way the app finds out. It must not turn into a row.
    @Test
    fun somebodyWhoIsNotStaff_neverGrowsTheRow() = runBlocking {
        val viewModel = viewModel(waiting = FakeAdminWaiting(answer = Result.success(null)))

        viewModel.loadPendingReports()

        assertNull(viewModel.state.value.pendingReports)
    }

    @Test
    fun theTrashCount_opensWithWhatItHeldLastTime() = runBlocking {
        val viewModel = viewModel(preferences = FakeAppPreferences(trashCount = 7))

        assertEquals(7, viewModel.state.value.trashCount)
    }

    /**
     * The account is [Account.Unknown] for a moment on the way in. Asked then,
     * it answers "no account", and a signed-in person loses the whole section.
     */
    @Test
    fun theBackupSection_waitsForTheAccountRatherThanAskingWhileItIsUnknown() = runBlocking {
        val account = FakeAccountRepository(initial = Account.Unknown)
        val viewModel = viewModel(account = account)

        viewModel.loadBackupSettings()
        account.accounts.value = FakeAccountRepository.signedIn

        assertNotNull(viewModel.state.firstWithin { it.backupSettings != null }.backupSettings)
    }

    // The first frame is the whole screen: the account and the backup row are
    // known before anything has been loaded, and only corrected afterwards.
    @Test
    fun opensWithTheAccountAndTheBackupRowAlreadyKnown() {
        val viewModel = viewModel(account = FakeAccountRepository(initial = FakeAccountRepository.signedIn))

        assertEquals(FakeAccountRepository.signedIn, viewModel.state.value.account)
        assertNotNull(viewModel.state.value.backupSettings)
    }

    @Test
    fun aGuest_hasNoBackupSectionAtAll() = runBlocking {
        val viewModel = viewModel(account = FakeAccountRepository())

        viewModel.loadBackupSettings()

        assertNull(viewModel.state.value.backupSettings)
    }

    // Backup stays on when its copy could not be deleted; the switch alone
    // would not say why turning it off did nothing.
    @Test
    fun turningBackupOff_whenTheCopyCannotBeDeleted_saysSo() = runBlocking {
        val viewModel = viewModel(backup = FakeBackup(BackupStop.Failed))

        viewModel.stopBackingUp()

        assertEquals(UserMessage.ActionFailed, withTimeout(WAIT_MILLIS) { viewModel.userMessages.first() })
    }

    @Test
    fun turningBackupOff_withListsNotHereYet_saysTheyAreOnTheirWay() = runBlocking {
        val viewModel = viewModel(backup = FakeBackup(BackupStop.NotAllHere))

        viewModel.stopBackingUp()

        assertEquals(UserMessage.BackupNotAllHere, withTimeout(WAIT_MILLIS) { viewModel.userMessages.first() })
    }

    @Test
    fun usageStatistics_openAsSaved_andTurnOff() = runBlocking {
        val preferences = FakeAppPreferences().apply { usageOn = false }
        val viewModel = viewModel(preferences = preferences)
        assertEquals(false, viewModel.state.value.sendUsage)

        viewModel.setSendUsage(true)

        assertEquals(true, viewModel.state.value.sendUsage)
        assertEquals(true, preferences.sendUsage())
    }

    private fun viewModel(
        preferences: FakeAppPreferences = FakeAppPreferences(),
        waiting: FakeAdminWaiting = FakeAdminWaiting(),
        account: AccountRepository = FakeAccountRepository(),
        backup: BoardBackup = FakeBackup(),
        repository: RecordingTierRepository = RecordingTierRepository(),
        exportWriter: ExportWriter = ExportWriter { _, _ -> },
    ) = SettingsViewModel(
        repository = repository,
        accountRepository = account,
        generationCredits = NoCredits,
        adminWaiting = waiting,
        backup = backup,
        preferences = preferences,
        colourChoice = ColourChoice(preferences),
        exportWriter = exportWriter,
    )

    private val exportStrings = TierListsExportStrings(
        header = "Lists",
        exportedOn = "Today",
        listCountText = { "$it lists" },
        rankedCountText = { "$it ranked" },
        unrankedCountText = { "$it unranked" },
        tierWithCaptionFormat = "%s %s",
        tierPlainFormat = "%s",
        tierEmptyLabel = "-",
        unrankedHeading = "Unranked",
    )

    /** Codex AD13: a slow provider holds nothing on the screen, and the end is said once, as it is. */
    @Test
    fun anExport_isWrittenAside_andItsEndSaidOnce() = runBlocking {
        val writing = CompletableDeferred<Unit>()
        val written = mutableListOf<Pair<String, String>>()
        val viewModel = viewModel(
            repository = RecordingTierRepository(publishedIdOfFirstList = "p1"),
            exportWriter = ExportWriter { destination, text ->
                writing.await()
                written += destination to text
            },
        )

        viewModel.export("content://exports/lists.txt", exportStrings)
        assertTrue(written.isEmpty())
        writing.complete(Unit)

        assertEquals(ExportOutcome.Written("content://exports/lists.txt", 1), withTimeout(WAIT_MILLIS) { viewModel.exports.first() })
        assertEquals("content://exports/lists.txt", written.single().first)
        assertTrue(written.single().second.contains("Local copy"))
        assertNull(withTimeoutOrNull(SHORT_MILLIS) { viewModel.exports.first() })
    }

    @Test
    fun anExportTheProviderRefuses_isSaidToHaveFailed_forTheSameFile() = runBlocking {
        val viewModel = viewModel(exportWriter = ExportWriter { _, _ -> throw IOException("provider gone") })

        viewModel.export("content://exports/lists.txt", exportStrings)

        assertEquals(ExportOutcome.Failed("content://exports/lists.txt"), withTimeout(WAIT_MILLIS) { viewModel.exports.first() })
    }
}

private object NoCredits : GenerationCredits {
    override suspend fun remaining(): Int? = null
    override fun lastKnown(): Int? = null
}

private class FakeBackup(private val stop: BackupStop = BackupStop.Stopped) : BoardBackup {
    override suspend fun settings() = settingsNow()

    override fun settingsNow() = BackupSettings(
        on = true,
        picturesOnWifiOnly = true,
        storedBytes = 0,
        lastSyncedAtMs = null,
    )

    override fun setPicturesOnWifiOnly(wifiOnly: Boolean) = Unit
    override fun start() = Unit
    override suspend fun stopAndDelete(): BackupStop = stop
}

private const val WAIT_MILLIS = 5_000L
private const val SHORT_MILLIS = 300L
