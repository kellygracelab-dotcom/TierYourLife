package com.artiuillab.tieryourlife.feature.community.data.cache

import android.content.Context
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** A link made here: whose ([owner] is null for a guest) and to which list. A guest's [claimToken] is all that proves it theirs. */
@Serializable
data class KeptRankingLink(val listId: String, val owner: String?, val code: String, val claimToken: String? = null)

/** The links this device made, so that sharing again changes the same one. */
@Singleton
class KeptRankingLinks internal constructor(file: File) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.filesDir, "ranking-links.json"))

    private val file = AtomicFile(file)
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()

    suspend fun read(listId: String, owner: String?): KeptRankingLink? =
        locked { all().firstOrNull { it.listId == listId && it.owner == owner } }

    /** In place of the one this person had to the list. */
    suspend fun keep(link: KeptRankingLink) = locked { write(all().without(link.listId, link.owner) + link) }

    suspend fun forget(link: KeptRankingLink) = locked { write(all().without(link.listId, link.owner)) }

    private fun List<KeptRankingLink>.without(listId: String, owner: String?) = filterNot { it.listId == listId && it.owner == owner }

    private suspend fun <T> locked(action: () -> T): T = lock.withLock { withContext(Dispatchers.IO) { action() } }

    private fun all(): List<KeptRankingLink> =
        runCatching { json.decodeFromString<List<KeptRankingLink>>(file.readFully().toString(Charsets.UTF_8)) }.getOrDefault(emptyList())

    private fun write(links: List<KeptRankingLink>) {
        try {
            val stream = file.startWrite()
            try {
                stream.write(json.encodeToString(links).toByteArray())
                file.finishWrite(stream)
            } catch (error: IOException) {
                file.failWrite(stream)
                throw error
            }
        } catch (error: IOException) {
            // The link works all the same; sharing again makes another.
            Timber.w(error, "Keeping a ranking's link failed")
        }
    }
}
