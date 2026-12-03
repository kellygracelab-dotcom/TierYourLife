package com.artiuillab.tieryourlife.feature.account.data.settings

import com.artiuillab.tieryourlife.core.network.ExpectedUser
import com.artiuillab.tieryourlife.core.network.PublicRulesGate
import com.artiuillab.tieryourlife.feature.account.data.remote.AcceptRulesDto
import com.artiuillab.tieryourlife.feature.account.data.remote.RulesApi
import com.artiuillab.tieryourlife.feature.account.data.remote.RulesDto
import com.artiuillab.tieryourlife.feature.account.data.remote.SettingsApi
import com.artiuillab.tieryourlife.feature.account.domain.model.Account
import com.artiuillab.tieryourlife.feature.account.domain.repository.AccountRepository
import com.artiuillab.tieryourlife.feature.account.domain.repository.PUBLIC_RULES_VERSION
import com.artiuillab.tieryourlife.feature.account.domain.repository.PublicRulesConsent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Asks once per account, before its first public contribution, and remembers the answer the account keeps.
 * A proxy that cannot be asked, or does not know the rules yet, decides for itself: it refuses when they are required.
 */
@Singleton
class ProxyPublicRules @Inject constructor(
    private val settings: SettingsApi,
    private val api: RulesApi,
    private val accounts: AccountRepository,
) : PublicRulesGate, PublicRulesConsent {

    private val mutex = Mutex()
    private val hosts = AtomicInteger()
    private val waiting = MutableStateFlow<String?>(null)
    private var reply: CompletableDeferred<Boolean>? = null

    /** The account known to have accepted the version this app shows. */
    private var acceptedBy: String? = null

    override val asking: StateFlow<String?> = waiting.asStateFlow()

    override suspend fun ensureAccepted(): Boolean = mutex.withLock {
        val uid = (accounts.current() as? Account.SignedIn)?.uid ?: return@withLock true
        if (acceptedBy == uid) return@withLock true
        val rules = read() ?: return@withLock true
        if (rules.version.isEmpty() || rules.acceptedVersion == rules.version) {
            acceptedBy = uid.takeIf { rules.version == PUBLIC_RULES_VERSION }
            return@withLock true
        }
        askAndKeep(uid, rules.version)
    }

    override suspend fun refused(): Boolean {
        mutex.withLock { acceptedBy = null }
        return ensureAccepted()
    }

    override fun answer(accepted: Boolean) {
        reply?.complete(accepted)
    }

    override fun attach(): AutoCloseable {
        hosts.incrementAndGet()
        return AutoCloseable { hosts.decrementAndGet() }
    }

    private suspend fun read(): RulesDto? = try {
        settings.settings().rules
    } catch (e: IOException) {
        Timber.i(e, "The rules for public content could not be read")
        null
    } catch (e: HttpException) {
        Timber.w(e, "The rules for public content could not be read")
        null
    }

    /** Rules of a version this app has no words for are not shown: accepting them would accept unread text. */
    private suspend fun askAndKeep(uid: String, version: String): Boolean {
        if (version != PUBLIC_RULES_VERSION || hosts.get() == 0 || !ask(version)) return false
        val kept = try {
            api.accept(AcceptRulesDto(version), ExpectedUser(uid))
        } catch (e: IOException) {
            Timber.i(e, "The rules accepted could not be kept")
            return false
        }
        if (!kept.isSuccessful) {
            Timber.w("The rules accepted were refused: %d", kept.code())
            return false
        }
        acceptedBy = uid
        return true
    }

    private suspend fun ask(version: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        reply = answer
        waiting.value = version
        return try {
            answer.await()
        } finally {
            waiting.value = null
            reply = null
        }
    }
}
