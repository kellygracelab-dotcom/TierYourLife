package com.artiuillab.tieryourlife.feature.tier.data.publish

import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.PublishedListSummary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * QA A-D2: deleted while its first publish waited, the answer came after the
 * client gave up, and the list stayed public with its board in the trash.
 */
class StrayListsTest {

    private class Community(private val lists: Map<String, String?>) : FakeCommunityRepository() {
        val takenDown = mutableListOf<String>()
        var unreadable = false
        override suspend fun myPublished(): Result<List<PublishedListSummary>> =
            if (unreadable) {
                Result.failure(IOException("offline"))
            } else {
                Result.success(
                    lists.map { (id, boardUid) ->
                        PublishedListSummary(
                            id = id, title = "Films", authorUid = ME, authorName = "", category = "films", itemCount = 1, updatedAtMillis = 0,
                            boardUid = boardUid,
                        )
                    },
                )
            }

        override suspend fun unpublish(publishedId: String): Result<Unit> {
            takenDown += publishedId
            return Result.success(Unit)
        }
    }

    private fun strays(
        community: Community,
        signedIn: String? = ME,
        claimed: Set<String> = emptySet(),
        publishingAgain: Boolean = false,
    ) = StrayLists(community, { signedIn }, { claimed }, { _, _ -> publishingAgain })

    @Test
    fun aListThatLandedAfterTheStop_isTakenDown() = runBlocking {
        val community = Community(mapOf("late" to BOARD, "other" to "another-board", "old" to null))

        assertTrue(strays(community).takeDown(ME, BOARD))

        assertEquals(listOf("late"), community.takenDown)
    }

    @Test
    fun aListABoardHereClaims_staysUp() = runBlocking {
        val community = Community(mapOf("again" to BOARD))

        assertTrue(strays(community, claimed = setOf("again")).takeDown(ME, BOARD))

        assertTrue(community.takenDown.isEmpty())
    }

    @Test
    fun theBoardOnItsWayOutAgain_isLeftForALaterLook() = runBlocking {
        val community = Community(mapOf("late" to BOARD))

        assertFalse(strays(community, publishingAgain = true).takeDown(ME, BOARD))

        assertTrue(community.takenDown.isEmpty())
    }

    @Test
    fun anotherAccountSignedIn_touchesNothing() = runBlocking {
        val community = Community(mapOf("late" to BOARD))

        assertFalse(strays(community, signedIn = "someone-else").takeDown(ME, BOARD))

        assertTrue(community.takenDown.isEmpty())
    }

    @Test
    fun theAccountsListsUnreadable_saysItCouldNotTell() = runBlocking {
        val community = Community(mapOf("late" to BOARD)).apply { unreadable = true }

        assertFalse(strays(community).takeDown(ME, BOARD))

        assertTrue(community.takenDown.isEmpty())
    }

    private companion object {
        const val ME = "me"
        const val BOARD = "board-uid"
    }
}
