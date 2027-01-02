package com.artiuillab.tieryourlife.feature.account.data.settings

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.feature.account.data.remote.AcceptRulesDto
import com.artiuillab.tieryourlife.feature.account.data.remote.ColourDto
import com.artiuillab.tieryourlife.feature.account.data.remote.ColourWriteDto
import com.artiuillab.tieryourlife.feature.account.data.remote.NoteCornerDto
import com.artiuillab.tieryourlife.feature.account.data.remote.NoteCornerWriteDto
import com.artiuillab.tieryourlife.feature.account.data.remote.RulesApi
import com.artiuillab.tieryourlife.feature.account.data.remote.RulesDto
import com.artiuillab.tieryourlife.feature.account.data.remote.SettingsApi
import com.artiuillab.tieryourlife.feature.account.data.remote.SettingsDto
import com.artiuillab.tieryourlife.feature.account.domain.FakeAccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.PUBLIC_RULES_VERSION
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/** Codex AD08: the rules are asked about once per account, kept by the account, and never accepted unseen. */
class ProxyPublicRulesTest {

    private class Proxy(var rules: RulesDto? = RulesDto(PUBLIC_RULES_VERSION), var offline: Boolean = false) : SettingsApi, RulesApi {
        var reads = 0
        val accepted = mutableListOf<Pair<String, String>>()

        override suspend fun settings(): SettingsDto {
            reads++
            if (offline) throw IOException("offline")
            return SettingsDto(rules = rules)
        }

        override suspend fun keepColour(colour: ColourWriteDto): ColourDto = error("not asked")

        override suspend fun keepNoteCorner(corner: NoteCornerWriteDto): NoteCornerDto = error("not asked")

        override suspend fun accept(body: AcceptRulesDto, expectedUser: ExpectedUser): Response<RulesDto> {
            if (body.version != rules?.version) return Response.error(409, """{"code":"RULES_CHANGED"}""".toResponseBody())
            accepted += expectedUser.uid to body.version
            rules = rules?.copy(acceptedVersion = body.version, acceptedAt = 1)
            return Response.success(rules)
        }
    }

    private val ann = Account.SignedIn(email = null, photoUrl = null, uid = "ann")
    private val proxy = Proxy()
    private val accounts = FakeAccountRepository(ann)
    private val rules = ProxyPublicRules(proxy, proxy, accounts)

    /** What [call] comes to when the person, asked, answers [accepted]. */
    private suspend fun answeredWith(accepted: Boolean, call: suspend () -> Boolean = { rules.ensureAccepted() }): Boolean = coroutineScope {
        val going = async { call() }
        withTimeout(5_000) { rules.asking.filterNotNull().first() }
        rules.answer(accepted)
        going.await()
    }

    @Test
    fun acceptedOnce_isAskedNoMore_andKeptByTheAccount() = runBlocking {
        rules.attach()

        assertTrue(answeredWith(true))
        assertTrue(rules.ensureAccepted())

        assertEquals(listOf("ann" to PUBLIC_RULES_VERSION), proxy.accepted)
        assertEquals(1, proxy.reads)
        assertNull(rules.asking.value)
    }

    @Test
    fun declined_goesNowhere_andIsAskedAgainNextTime() = runBlocking {
        rules.attach()

        assertFalse(answeredWith(false))
        assertTrue(proxy.accepted.isEmpty())
        assertTrue(answeredWith(true))
    }

    @Test
    fun acceptedElsewhere_isNotAskedHere() = runBlocking {
        proxy.rules = RulesDto(PUBLIC_RULES_VERSION, acceptedVersion = PUBLIC_RULES_VERSION)

        assertTrue(rules.ensureAccepted())
        assertNull(rules.asking.value)
    }

    @Test
    fun withNoScreenToShowThem_nothingIsAskedOrAccepted() = runBlocking {
        rules.attach().close()

        assertFalse(rules.ensureAccepted())
        assertTrue(proxy.accepted.isEmpty())
    }

    @Test
    fun rulesThisAppHasNoWordsFor_areNotAcceptedUnseen() = runBlocking {
        rules.attach()
        proxy.rules = RulesDto("2027-01-01", acceptedVersion = PUBLIC_RULES_VERSION)

        assertFalse(rules.ensureAccepted())
        assertNull(rules.asking.value)
        assertTrue(proxy.accepted.isEmpty())
    }

    @Test
    fun aGuest_orAProxyThatCannotSay_isLeftToTheProxy() = runBlocking {
        accounts.accounts.value = Account.Guest
        assertTrue(rules.ensureAccepted())
        assertEquals(0, proxy.reads)

        accounts.accounts.value = ann
        proxy.offline = true
        assertTrue(rules.ensureAccepted())
        proxy.offline = false
        proxy.rules = null
        assertTrue(rules.ensureAccepted())
    }

    @Test
    fun aRefusalForgetsWhatWasKnown_andAsksAgain() = runBlocking {
        rules.attach()
        assertTrue(answeredWith(true))
        proxy.rules = RulesDto(PUBLIC_RULES_VERSION)

        assertTrue(answeredWith(true) { rules.refused() })
        assertEquals(2, proxy.accepted.size)
    }

    @Test
    fun anotherAccount_isAskedForItself() = runBlocking {
        rules.attach()
        assertTrue(answeredWith(true))
        accounts.accounts.value = Account.SignedIn(email = null, photoUrl = null, uid = "bob")
        proxy.rules = RulesDto(PUBLIC_RULES_VERSION)

        assertTrue(answeredWith(true))
        assertEquals(listOf("ann", "bob"), proxy.accepted.map { it.first })
    }
}
