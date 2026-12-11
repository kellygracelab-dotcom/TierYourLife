package com.artiuillab.tieryourlife.feature.community.data.admin

import com.artiuillab.tieryourlife.core.network.networkJson
import com.artiuillab.tieryourlife.core.settings.FakeAppPreferences
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.AdminCountsDto
import com.artiuillab.tieryourlife.feature.community.data.remote.dto.toAdminCounts
import com.artiuillab.tieryourlife.feature.community.data.remote.isTurnedAway
import com.artiuillab.tieryourlife.feature.community.domain.FakeCommunityRepository
import com.artiuillab.tieryourlife.feature.community.domain.model.AdminCounts
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** What waits for staff, as the website counts it: every queue added up, and nothing at all for everyone else. */
class StoredAdminWaitingTest {

    private class Counting(var answer: Result<AdminCounts?>) : FakeCommunityRepository() {
        var asked = 0
        override suspend fun adminCounts(): Result<AdminCounts?> {
            asked++
            return answer
        }
    }

    @Test
    fun theServersFiveQueues_addUpAsOnTheWebsite() {
        val counts = networkJson.decodeFromString(
            AdminCountsDto.serializer(),
            """{"reports":2,"proposals":1,"awaitingApproval":4,"updatesAwaiting":3,"subjectReports":5}""",
        ).toAdminCounts()

        assertEquals(15, counts.total)
    }

    @Test
    fun aQueueTheServerLeftOut_isEmpty() {
        val counts = networkJson.decodeFromString(AdminCountsDto.serializer(), """{"awaitingApproval":2}""").toAdminCounts()

        assertEquals(AdminCounts(awaitingApproval = 2), counts)
    }

    @Test
    fun onlyAForbidden_meansNotStaff() {
        fun refusal(code: Int) = HttpException(Response.error<Any>(code, "{}".toResponseBody("application/json".toMediaType())))

        assertTrue(refusal(403).isTurnedAway())
        assertFalse(refusal(500).isTurnedAway())
        assertFalse(IOException("offline").isTurnedAway())
    }

    @Test
    fun startsWithWhatItSaidLastTime() {
        val waiting = StoredAdminWaiting(Counting(Result.success(null)), FakeAppPreferences(pendingReports = 7))

        assertEquals(7, waiting.counts.value?.total)
    }

    @Test
    fun anAnswer_isRememberedForNextTime() = runBlocking {
        val prefs = FakeAppPreferences()
        val waiting = StoredAdminWaiting(Counting(Result.success(AdminCounts(reports = 1, awaitingApproval = 2))), prefs)

        waiting.refresh()

        assertEquals(3, waiting.counts.value?.total)
        assertEquals(3, prefs.lastKnownPendingReports())
    }

    @Test
    fun somebodyWhoIsNotStaff_hasNoCountAndNothingRemembered() = runBlocking {
        val prefs = FakeAppPreferences(pendingReports = 4)
        val waiting = StoredAdminWaiting(Counting(Result.success(null)), prefs)

        waiting.refresh()

        assertNull(waiting.counts.value)
        assertNull(prefs.lastKnownPendingReports())
    }

    @Test
    fun aFailure_leavesTheCountWhereItWas() = runBlocking {
        val prefs = FakeAppPreferences(pendingReports = 4)
        val waiting = StoredAdminWaiting(Counting(Result.failure(IOException("offline"))), prefs)

        waiting.refresh()

        assertEquals(4, waiting.counts.value?.total)
        assertEquals(4, prefs.lastKnownPendingReports())
    }

    // Asking everyone in the background would be a 403 for every reader on every return to the app.
    @Test
    fun inTheBackground_onlyKnownStaffAreAsked() = runBlocking {
        val stranger = Counting(Result.success(AdminCounts(reports = 1)))
        StoredAdminWaiting(stranger, FakeAppPreferences()).refreshIfStaff()
        val staff = Counting(Result.success(AdminCounts(reports = 1)))
        StoredAdminWaiting(staff, FakeAppPreferences(pendingReports = 0)).refreshIfStaff()

        assertEquals(0, stranger.asked)
        assertEquals(1, staff.asked)
    }

    @Test
    fun forgetting_dropsTheCountAndWhatWasRemembered() {
        val prefs = FakeAppPreferences(pendingReports = 4)
        val waiting = StoredAdminWaiting(Counting(Result.success(null)), prefs)

        waiting.forget()

        assertNull(waiting.counts.value)
        assertNull(prefs.lastKnownPendingReports())
    }
}
