package com.artiuillab.tieryourlife.feature.push.domain

import kotlinx.coroutines.flow.StateFlow

/**
 * «Notify me when it's made» under a search that found nothing (Design's
 * brief of 11.12, П4): only what the person asked for is kept, for 60 days,
 * and the phone is told when the list is made.
 */
interface SearchWaits {
    /** The searches this phone waits for, as [key] writes them. */
    val waiting: StateFlow<Set<String>>

    /** Asks the server which searches wait, once per run of the app. */
    suspend fun load()

    suspend fun wait(query: String): WaitAnswer

    suspend fun cancel(query: String): Boolean

    companion object {
        /** Close enough to the server's folding that the same search shows as waiting. */
        fun key(query: String): String = query.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}

enum class WaitAnswer { Waiting, TooMany, NotKept, Failed }
