package com.artiuillab.tieryourlife.feature.tier.data.publish

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.CommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.repository.PublishCarrier
import com.artiuillab.tieryourlife.feature.tier.data.local.dao.BoardSyncDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Looks, a few times over the next minutes, for a list a stopped request put out after all. */
interface StrayLookout {
    fun watch(owner: String, boardUid: String)
}

/**
 * QA A-D2: Delete or Take it down stops a publish whose answer never came,
 * finds nothing, and the server finishes the publish a few seconds later. The
 * list it made is public with nobody's board behind it. Each of the account's
 * lists published from that board, that no board here claims, is taken down.
 */
class StrayLists internal constructor(
    private val community: CommunityRepository,
    private val signedInAs: suspend () -> String?,
    private val claimed: suspend (owner: String) -> Set<String>,
    private val publishingAgain: suspend (owner: String, boardUid: String) -> Boolean,
) {

    @Inject constructor(
        community: CommunityRepository,
        accounts: AccountRepository,
        dao: BoardSyncDao,
        carrier: PublishCarrier,
    ) : this(
        community = community,
        signedInAs = { (accounts.current() as? Account.SignedIn)?.recordKey },
        claimed = { owner -> dao.boardsOf(owner).mapNotNullTo(mutableSetOf()) { it.publishedId } },
        publishingAgain = { owner, uid -> dao.boardsOf(owner).any { it.uid == uid && it.id in carrier.going.value } },
    )

    /**
     * False when it could not tell: another account signed in, the board on
     * its way out again, or no answer about the account's lists.
     */
    suspend fun takeDown(owner: String, boardUid: String): Boolean {
        if (signedInAs() != owner || publishingAgain(owner, boardUid)) return false
        val lists = community.myPublished().getOrElse { return false }
        val claims = claimed(owner)
        var allDown = true
        lists.filter { it.boardUid == boardUid && it.id !in claims }.forEach { stray ->
            community.unpublish(stray.id)
                .onSuccess { Timber.i("A list a stopped publish put out after all is taken down") }
                .onFailure { failure ->
                    allDown = false
                    Timber.w(failure, "Could not take down a list a stopped publish put out")
                }
        }
        return allDown
    }
}

/**
 * Half a minute, two minutes and ten minutes after the stop, each with a
 * connection: a request can still be on the server long after the phone gave
 * up on it. Through WorkManager, so a closed app still looks.
 */
@Singleton
class WorkManagerStrayLookout @Inject constructor(
    @ApplicationContext private val context: Context,
) : StrayLookout {

    private val work by lazy { WorkManager.getInstance(context) }

    override fun watch(owner: String, boardUid: String) {
        AFTER_SECONDS.forEachIndexed { look, after ->
            val request = OneTimeWorkRequestBuilder<StrayListWorker>()
                .setInputData(workDataOf(OWNER to owner, BOARD_UID to boardUid))
                .setInitialDelay(after, TimeUnit.SECONDS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            // Replaced: a second stop of the same board starts the looking over.
            work.enqueueUniqueWork("stray-$boardUid-$look", ExistingWorkPolicy.REPLACE, request)
        }
    }

    private companion object {
        val AFTER_SECONDS = listOf(30L, 120L, 600L)
    }
}

class StrayListWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val owner = inputData.getString(OWNER) ?: return Result.success()
        val boardUid = inputData.getString(BOARD_UID) ?: return Result.success()
        EntryPointAccessors.fromApplication(applicationContext, StrayListsEntryPoint::class.java).strayLists().takeDown(owner, boardUid)
        return Result.success()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StrayListsEntryPoint {
    fun strayLists(): StrayLists
}

private const val OWNER = "owner"
private const val BOARD_UID = "boardUid"
