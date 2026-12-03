package com.artiuillab.tieryourlife.core.network

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.HttpURLConnection.HTTP_FORBIDDEN

private const val RULES_NOT_ACCEPTED = "RULES_NOT_ACCEPTED"

/**
 * The rules for public content (Proxy CONTRACT.md, "Rules for public content"; Play's user-generated content
 * policy): an account accepts them before anything of its own reaches other people.
 */
interface PublicRulesGate {
    /** True when the account may go on: it accepted, it is a guest, or there is nothing to ask. False: declined, or nobody to ask. */
    suspend fun ensureAccepted(): Boolean

    /** The proxy refused for the rules: what was known is forgotten and the person is asked again. */
    suspend fun refused(): Boolean
}

/** A public contribution that did not go, because its rules were not accepted. An IOException, as OkHttp lets an interceptor throw. */
class RulesNotAccepted : IOException("The rules for public content were not accepted")

/**
 * Every public contribution, whichever screen or worker sends it, waits here for the rules to be accepted,
 * and one refused for them is asked about and sent again as it was: after consent the same action goes on.
 */
class PublicRulesInterceptor(private val gate: () -> PublicRulesGate?) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val rules = gate()?.takeIf { request.isPublicContribution() } ?: return chain.proceed(request)
        if (!runBlocking { rules.ensureAccepted() }) throw RulesNotAccepted()
        val response = chain.proceed(request)
        if (response.code != HTTP_FORBIDDEN || response.refusalCode() != RULES_NOT_ACCEPTED) return response
        response.close()
        if (!runBlocking { rules.refused() }) throw RulesNotAccepted()
        return chain.proceed(request)
    }
}

// Two words after lists that are not a list: "stats" is the anonymous counts every Play build sends at its start.
private val NOT_A_LIST = setOf("classify", "search-misses", "report", "stats")

/**
 * The routes the contract names: a list published or updated, a ranking shown, one's name and face on
 * everything, a topic or a section proposed. Matched from the end, whatever path the proxy sits under.
 */
internal fun Request.isPublicContribution(): Boolean {
    val path = url.pathSegments.filter { it.isNotEmpty() }
    fun endsWith(vararg tail: String?) = path.size >= tail.size &&
        tail.withIndex().all { (i, part) -> part == null || path[path.size - tail.size + i] == part }
    return when (method) {
        "PATCH" -> endsWith("lists")
        "PUT" -> endsWith("lists", null, "rankings", "mine")
        "POST" -> endsWith("lists") ||
            endsWith("lists", "sections", "proposals") ||
            (endsWith("lists", null) && path.last() !in NOT_A_LIST)
        else -> false
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PublicRulesModule {
    @BindsOptionalOf
    abstract fun publicRulesGate(): PublicRulesGate
}
